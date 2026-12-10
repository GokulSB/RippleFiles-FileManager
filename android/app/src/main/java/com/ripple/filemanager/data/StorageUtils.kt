package com.ripple.filemanager.data

import android.app.usage.StorageStatsManager
import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import java.io.File

object StorageUtils {

    const val BYTES_PER_DECIMAL_GB = 1_000_000_000L

    fun bytesToDecimalGb(bytes: Long): Float {
        if (bytes <= 0L) return 0f
        return (bytes.toDouble() / BYTES_PER_DECIMAL_GB.toDouble()).toFloat()
    }

    /**
     * Resolves (totalBytes, freeBytes) for internal shared storage using StorageStatsManager
     * (API 26+) so total capacity matches advertised physical storage (e.g. 256 GB),
     * falling back to StatFs if unavailable.
     */
    fun getInternalStorageBytes(context: Context): Pair<Long, Long> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val statsManager = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                if (statsManager != null) {
                    val totalBytes = statsManager.getTotalBytes(StorageManager.UUID_DEFAULT)
                    val freeBytes = statsManager.getFreeBytes(StorageManager.UUID_DEFAULT)
                    if (totalBytes > 0L) {
                        return totalBytes to freeBytes.coerceIn(0L, totalBytes)
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return try {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            val totalBytes = stat.totalBytes
            val freeBytes = stat.availableBytes.coerceIn(0L, totalBytes)
            totalBytes to freeBytes
        } catch (_: Throwable) {
            try {
                val stat = StatFs(Environment.getDataDirectory().absolutePath)
                val totalBytes = stat.totalBytes
                val freeBytes = stat.availableBytes.coerceIn(0L, totalBytes)
                totalBytes to freeBytes
            } catch (_: Throwable) {
                0L to 0L
            }
        }
    }

    /**
     * Returns internal storage (totalGb, freeGb) in decimal GB (1 GB = 1,000,000,000 bytes).
     */
    fun getInternalStorageGb(context: Context): Pair<Float, Float> {
        val (totalBytes, freeBytes) = getInternalStorageBytes(context)
        return bytesToDecimalGb(totalBytes) to bytesToDecimalGb(freeBytes)
    }

    @Immutable
    data class ExternalStorageVolume(
        val id: String,
        val label: String,
        val path: String,
        val isOtg: Boolean,
        val totalGb: Float,
        val freeGb: Float
    )

    fun classifyOtgVolume(
        description: String?,
        path: String,
        hasUsbMassStorage: Boolean,
        alreadyHasSdCard: Boolean
    ): Boolean {
        val desc = description?.lowercase().orEmpty()
        val p = path.lowercase()
        if (desc.contains("usb") || desc.contains("otg") || desc.contains("flash") ||
            desc.contains("thumb") || desc.contains("udisk") || desc.contains("mass storage") ||
            desc.contains("external drive")
        ) {
            return true
        }
        if (desc.contains("sd") || desc.contains("memory card") || desc.contains("tf card")) {
            return false
        }
        if (p.contains("usb") || p.contains("udisk") || p.contains("otg")) {
            return true
        }
        if (alreadyHasSdCard || hasUsbMassStorage) {
            return true
        }
        return false
    }

    private fun hasConnectedUsbMassStorage(context: Context): Boolean {
        return try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return false
            usbManager.deviceList.values.any { device ->
                device.deviceClass == UsbConstants.USB_CLASS_MASS_STORAGE ||
                    (0 until device.interfaceCount).any { idx ->
                        device.getInterface(idx).interfaceClass == UsbConstants.USB_CLASS_MASS_STORAGE
                    }
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun resolveVolumePath(volume: StorageVolume): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val dir = volume.directory
            if (dir != null) {
                var p = dir.absolutePath
                if (p.startsWith("/mnt/media_rw/")) {
                    p = p.replace("/mnt/media_rw/", "/storage/")
                }
                val f = File(p)
                if (f.exists() || f.canRead()) return p
            }
        }
        val uuid = volume.uuid
        if (!uuid.isNullOrEmpty()) {
            return File("/storage/$uuid").absolutePath
        }
        return try {
            val getPathMethod = volume.javaClass.getMethod("getPath")
            val rawPath = getPathMethod.invoke(volume) as? String
            if (!rawPath.isNullOrEmpty()) {
                if (rawPath.startsWith("/mnt/media_rw/")) rawPath.replace("/mnt/media_rw/", "/storage/") else rawPath
            } else null
        } catch (_: Exception) {
            null
        }
    }

    private fun readVolumeStats(path: String): Pair<Float, Float> {
        return try {
            val stat = StatFs(path)
            bytesToDecimalGb(stat.totalBytes) to bytesToDecimalGb(stat.availableBytes)
        } catch (_: Throwable) {
            0f to 0f
        }
    }

    /**
     * Discovers all mounted removable external volumes (SD cards and USB OTG drives).
     */
    fun getExternalVolumes(context: Context): List<ExternalStorageVolume> {
        val result = mutableListOf<ExternalStorageVolume>()
        val seenPaths = mutableSetOf<String>()
        val hasUsbMass = hasConnectedUsbMassStorage(context)

        fun addCandidate(rawPath: String, description: String?) {
            var clean = rawPath.trimEnd('/')
            if (clean.startsWith("/mnt/media_rw/")) {
                clean = clean.replace("/mnt/media_rw/", "/storage/")
            }
            if (clean.isBlank() || clean == "/storage" || clean.startsWith("/storage/emulated") || clean.startsWith("/storage/self")) {
                return
            }
            val canonical = runCatching { File(clean).canonicalPath }.getOrDefault(clean)
            if (!seenPaths.add(canonical) && !seenPaths.add(clean)) return
            seenPaths.add(clean)
            val file = File(clean)
            if (!file.exists() && !file.canRead()) return

            val alreadyHasSd = result.any { !it.isOtg }
            val isOtg = classifyOtgVolume(description, clean, hasUsbMass, alreadyHasSd)
            val (totalGb, freeGb) = readVolumeStats(clean)
            val fallbackName = File(clean).name.ifBlank { "USB Drive" }
            val label = when {
                !description.isNullOrBlank() && !description.equals("Internal shared storage", ignoreCase = true) -> description
                isOtg -> "USB Drive ($fallbackName)"
                else -> "SD Card"
            }
            val id = if (isOtg) "otg_$clean" else "sd"
            result.add(
                ExternalStorageVolume(
                    id = id,
                    label = label,
                    path = clean,
                    isOtg = isOtg,
                    totalGb = totalGb,
                    freeGb = freeGb
                )
            )
        }

        // 1. StorageManager.storageVolumes (API 24+)
        try {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            if (sm != null) {
                for (volume in sm.storageVolumes) {
                    if (!volume.isPrimary) {
                        val state = volume.state
                        if (state != Environment.MEDIA_MOUNTED && state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                            continue
                        }
                        val resolved = resolveVolumePath(volume) ?: continue
                        val desc = runCatching { volume.getDescription(context) }.getOrNull()
                        addCandidate(resolved, desc)
                    }
                }
            }
        } catch (_: Exception) {}

        // 2. ContextCompat.getExternalFilesDirs
        try {
            val externalDirs = ContextCompat.getExternalFilesDirs(context, null)
            val primaryRoot = Environment.getExternalStorageDirectory().absolutePath
            for (dir in externalDirs) {
                if (dir != null) {
                    var p = dir.absolutePath
                    if (p.startsWith("/mnt/media_rw/")) {
                        p = p.replace("/mnt/media_rw/", "/storage/")
                    }
                    if (!p.startsWith(primaryRoot) && !p.contains("emulated")) {
                        val idx = p.indexOf("/Android", ignoreCase = true)
                        val root = if (idx != -1) p.substring(0, idx) else p
                        addCandidate(root, null)
                    }
                }
            }
        } catch (_: Exception) {}

        // 3. /proc/mounts
        try {
            val mountsFile = File("/proc/mounts")
            if (mountsFile.exists() && mountsFile.canRead()) {
                mountsFile.useLines { lines ->
                    lines.map { it.split("\\s+".toRegex()) }
                        .filter { it.size >= 2 }
                        .map { it[1] }
                        .filter { mp ->
                            (mp.startsWith("/storage/") &&
                                !mp.startsWith("/storage/emulated") &&
                                !mp.startsWith("/storage/self") &&
                                mp != "/storage") ||
                                mp.startsWith("/mnt/usb") ||
                                mp.startsWith("/mnt/media_rw/")
                        }
                        .forEach { mp -> addCandidate(mp, null) }
                }
            }
        } catch (_: Exception) {}

        // 4. Directly scan /storage mount directory
        try {
            val storageDir = File("/storage")
            if (storageDir.exists() && storageDir.isDirectory) {
                storageDir.listFiles()?.forEach { file ->
                    val name = file.name
                    if (file.isDirectory &&
                        name != "emulated" &&
                        name != "self" &&
                        name != "knox" &&
                        !name.startsWith(".")
                    ) {
                        addCandidate(file.absolutePath, null)
                    }
                }
            }
        } catch (_: Exception) {}

        return result
    }

    /**
     * Resolves the mounted root path of the primary secondary/removable SD Card.
     * Returns an accessible path like "/storage/1234-5678", or null if no SD Card is present.
     */
    fun getSdCardPath(context: Context): String? {
        return getExternalVolumes(context).firstOrNull { !it.isOtg }?.path
    }

    /**
     * Calculates storage stats (Total GB, Free GB) for the given SD card path or context.
     */
    fun getSdCardStats(context: Context, path: String?): Pair<Float, Float> {
        val resolvedPath = path ?: getSdCardPath(context)
        if (resolvedPath != null) {
            try {
                val stat = StatFs(resolvedPath)
                val totalGb = bytesToDecimalGb(stat.totalBytes)
                val freeGb = bytesToDecimalGb(stat.availableBytes)
                if (totalGb > 0f) return Pair(totalGb, freeGb)
            } catch (_: Exception) {}
        }

        // Secondary fallback: check ContextCompat.getExternalFilesDirs
        try {
            val dirs = ContextCompat.getExternalFilesDirs(context, null)
            val primaryRoot = Environment.getExternalStorageDirectory().absolutePath
            for (dir in dirs) {
                if (dir != null && !dir.path.contains("emulated") && !dir.path.startsWith(primaryRoot)) {
                    try {
                        val stat = StatFs(dir.path)
                        val totalGb = bytesToDecimalGb(stat.totalBytes)
                        val freeGb = bytesToDecimalGb(stat.availableBytes)
                        if (totalGb > 0f) return Pair(totalGb, freeGb)
                    } catch (_: Exception) {}
                }
            }
        } catch (_: Exception) {}

        return Pair(0f, 0f)
    }

    /**
     * Determines whether the given location represents an OTG USB drive.
     */
    fun findMatchingOtgVolume(
        location: String,
        otgVolumes: List<ExternalStorageVolume>
    ): ExternalStorageVolume? {
        return otgVolumes.firstOrNull { vol ->
            location == vol.path || location.startsWith("${vol.path}/")
        }
    }

    /**
     * Determines whether the given location represents the SD Card.
     */
    fun isSdCardLocation(location: String, sdCardPath: String?): Boolean {
        if (location == "sd" || location.startsWith("sd:") || location.startsWith("sd/")) return true
        if (sdCardPath != null && (location == sdCardPath || location.startsWith("$sdCardPath/"))) return true
        if (location.startsWith("/storage/") && !location.startsWith("/storage/emulated") && !location.startsWith("/storage/self")) return true
        if (location.startsWith("/mnt/media_rw/")) return true
        return false
    }
}
