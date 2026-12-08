package com.ripple.filemanager.data.smb

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class DiscoveredSmbHost(
    val ipAddress: String,
    val displayName: String,
    val port: Int = 445,
    val source: String
)

object SmbNetworkScanner {
    private const val TAG = "SmbNetworkScanner"
    private const val SMB_SERVICE_TYPE = "_smb._tcp."

    private val COMMON_SHARES = listOf(
        "Public", "Shared", "Share", "Files", "Media", "Documents",
        "Downloads", "Videos", "Movies", "Music", "Photos", "Pictures",
        "Users", "Home", "Data", "Backup", "Storage", "NAS",
        "usb", "usb1", "sda1", "C", "D", "E"
    )

    /**
     * Discovers SMB/Samba hosts on the local network using both mDNS (_smb._tcp.)
     * and an active parallel port-445 subnet sweep with NetBIOS / reverse-DNS naming.
     */
    fun discoverHosts(context: Context): Flow<List<DiscoveredSmbHost>> = channelFlow {
        val appCtx = context.applicationContext
        val found = ConcurrentHashMap<String, DiscoveredSmbHost>()

        fun publish() {
            val sorted = found.values.sortedWith(
                compareBy<DiscoveredSmbHost> { it.displayName == it.ipAddress }
                    .thenBy { it.displayName.lowercase() }
                    .thenBy { it.ipAddress }
            )
            trySend(sorted)
        }

        fun upsertHost(host: DiscoveredSmbHost) {
            val existing = found[host.ipAddress]
            if (existing == null ||
                (existing.displayName == existing.ipAddress && host.displayName != host.ipAddress) ||
                (existing.source == "LAN" && host.source == "mDNS")
            ) {
                found[host.ipAddress] = host
                publish()
            }
        }

        val wifiManager = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = try {
            wifiManager?.createMulticastLock("RippleSmbDiscovery")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
            null
        }

        val nsdManager = appCtx.getSystemService(Context.NSD_SERVICE) as? NsdManager
        val resolveQueue = Channel<NsdServiceInfo>(Channel.UNLIMITED)
        var discoveryListener: NsdManager.DiscoveryListener? = null
        val nsdScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        // Serialized NsdManager resolution worker (avoids FAILURE_ALREADY_ACTIVE)
        nsdScope.launch {
            for (serviceInfo in resolveQueue) {
                if (nsdManager == null) break
                val done = kotlinx.coroutines.CompletableDeferred<Unit>()
                try {
                    @Suppress("DEPRECATION")
                    nsdManager.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(si: NsdServiceInfo, errorCode: Int) {
                                done.complete(Unit)
                            }

                            override fun onServiceResolved(si: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val addr = si.host?.hostAddress
                                val port = si.port.takeIf { it > 0 } ?: 445
                                val name = si.serviceName?.trim().orEmpty()
                                if (!addr.isNullOrBlank()) {
                                    upsertHost(
                                        DiscoveredSmbHost(
                                            ipAddress = addr,
                                            displayName = name.ifBlank { addr },
                                            port = port,
                                            source = "mDNS"
                                        )
                                    )
                                }
                                done.complete(Unit)
                            }
                        }
                    )
                    kotlinx.coroutines.withTimeoutOrNull(1800L) { done.await() }
                } catch (_: Exception) {
                    done.complete(Unit)
                }
            }
        }

        if (nsdManager != null) {
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {}
                override fun onServiceFound(service: NsdServiceInfo) {
                    if (service.serviceType.contains("_smb")) {
                        resolveQueue.trySend(service)
                    }
                }
                override fun onServiceLost(service: NsdServiceInfo) {}
                override fun onDiscoveryStopped(serviceType: String) {}
                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    try { nsdManager.stopServiceDiscovery(this) } catch (_: Exception) {}
                }
                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    try { nsdManager.stopServiceDiscovery(this) } catch (_: Exception) {}
                }
            }
            discoveryListener = listener
            try {
                nsdManager.discoverServices(SMB_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            } catch (e: Exception) {
                Log.w(TAG, "mDNS discovery start failed", e)
            }
        }

        val scanJob = launch(Dispatchers.IO) {
            val localIps = getLocalLanIpv4Addresses(appCtx)
            val semaphore = Semaphore(48)
            val targets = linkedSetOf<String>()
            for (localIp in localIps) {
                val parts = localIp.split(".")
                if (parts.size == 4) {
                    val prefix = "${parts[0]}.${parts[1]}.${parts[2]}"
                    for (hostOctet in 1..254) {
                        val candidate = "$prefix.$hostOctet"
                        if (candidate != localIp) {
                            targets.add(candidate)
                        }
                    }
                }
            }

            if (targets.isNotEmpty()) {
                coroutineScope {
                    targets.map { ip ->
                        async {
                            semaphore.withPermit {
                                if (isTcpPortOpen(ip, 445, timeoutMs = 350)) {
                                    val friendly = resolveNetBiosName(ip)
                                        ?: resolveReverseDns(ip)
                                        ?: ip
                                    upsertHost(
                                        DiscoveredSmbHost(
                                            ipAddress = ip,
                                            displayName = friendly,
                                            port = 445,
                                            source = "LAN"
                                        )
                                    )
                                }
                            }
                        }
                    }.awaitAll()
                }
            }
            // Allow trailing mDNS responses to finish resolving
            delay(1200L)
            publish()
            close()
        }

        awaitClose {
            scanJob.cancel()
            resolveQueue.close()
            nsdScope.cancel()
            discoveryListener?.let { listener ->
                try { nsdManager?.stopServiceDiscovery(listener) } catch (_: Exception) {}
            }
            try {
                if (multicastLock?.isHeld == true) multicastLock.release()
            } catch (_: Exception) {}
        }
    }

    /**
     * Connects to a host and probes accessible SMB shares using supplied credentials (or guest/anonymous).
     */
    suspend fun discoverShareNames(
        host: String,
        port: Int,
        username: String,
        password: String,
        domain: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        var client: SMBClient? = null
        try {
            val config = SmbConfig.builder()
                .withTimeout(6, TimeUnit.SECONDS)
                .withSoTimeout(6, TimeUnit.SECONDS)
                .build()
            client = SMBClient(config)
            val conn = client.connect(host.trim(), port)

            val session = if (username.isBlank()) {
                try {
                    conn.authenticate(AuthenticationContext.guest())
                } catch (_: Exception) {
                    conn.authenticate(AuthenticationContext.anonymous())
                }
            } else {
                conn.authenticate(
                    AuthenticationContext(
                        username.trim(),
                        password.toCharArray(),
                        domain.trim()
                    )
                )
            }

            val candidates = buildList {
                if (username.isNotBlank()) add(username.trim())
                addAll(COMMON_SHARES)
            }.distinct()

            val discovered = mutableListOf<String>()
            session.use { s ->
                for (name in candidates) {
                    try {
                        val share = s.connectShare(name)
                        if (share is DiskShare) {
                            discovered.add(name)
                        }
                        try { share.close() } catch (_: Exception) {}
                    } catch (_: Exception) {
                        // Share does not exist or access denied; skip
                    }
                }
            }
            Result.success(discovered)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try { client?.close() } catch (_: Exception) {}
        }
    }

    private fun isTcpPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveReverseDns(ip: String): String? {
        return try {
            val hostName = InetAddress.getByName(ip).canonicalHostName
            if (!hostName.isNullOrBlank() && hostName != ip) hostName.removeSuffix(".local") else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Sends a single NetBIOS NBSTAT (UDP/137) query to extract the Windows/Samba computer name.
     */
    private fun resolveNetBiosName(ip: String): String? {
        val query = byteArrayOf(
            0x13, 0x37,             // Transaction ID
            0x00, 0x00,             // Flags: Query
            0x00, 0x01,             // Questions: 1
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x20,                   // Name length (32 encoded bytes)
            0x43, 0x4B,             // Encoded '*' (CK) + 15x 'A' (0x41) = wildcard CKAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41, 0x41,
            0x00,                   // Terminator
            0x00, 0x21,             // Type: NBSTAT (0x0021)
            0x00, 0x01              // Class: IN (0x0001)
        )
        return try {
            DatagramSocket().use { socket ->
                socket.soTimeout = 280
                val addr = InetAddress.getByName(ip)
                socket.send(DatagramPacket(query, query.size, addr, 137))
                val buf = ByteArray(1024)
                val response = DatagramPacket(buf, buf.size)
                socket.receive(response)
                val len = response.length
                if (len < 57) return null
                val nameCount = buf[56].toInt() and 0xFF
                var offset = 57
                for (i in 0 until nameCount) {
                    if (offset + 18 > len) break
                    val rawName = String(buf, offset, 15, Charsets.US_ASCII).trim()
                    val suffix = buf[offset + 15].toInt() and 0xFF
                    val flags = ((buf[offset + 16].toInt() and 0xFF) shl 8) or (buf[offset + 17].toInt() and 0xFF)
                    val isGroup = (flags and 0x8000) != 0
                    if (!isGroup && (suffix == 0x20 || suffix == 0x00) && rawName.isNotBlank()) {
                        return rawName
                    }
                    offset += 18
                }
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getLocalLanIpv4Addresses(context: Context): List<String> {
        val ips = linkedSetOf<String>()
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val network = cm?.activeNetwork
            val caps = cm?.getNetworkCapabilities(network)
            val isLanTransport = caps != null && (
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                )
            if (isLanTransport) {
                cm.getLinkProperties(network)?.linkAddresses?.forEach { linkAddr ->
                    val addr = linkAddr.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        addr.hostAddress?.let { ips.add(it) }
                    }
                }
            }
        } catch (_: Exception) {}

        if (ips.isEmpty()) {
            try {
                val ifaces = NetworkInterface.getNetworkInterfaces()
                while (ifaces.hasMoreElements()) {
                    val iface = ifaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                            addr.hostAddress?.let { ips.add(it) }
                        }
                    }
                }
            } catch (_: Exception) {}
        }
        return ips.toList()
    }
}
