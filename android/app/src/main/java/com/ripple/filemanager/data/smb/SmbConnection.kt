package com.ripple.filemanager.data.smb

data class SmbConnection(
    val id: String,          // UUID
    val displayName: String, // user-facing label, e.g. "Bedroom NAS"
    val host: String,
    val port: Int = 445,
    val shareName: String,
    val domain: String = "",
    val username: String,
    // Optional remote/abroad address (e.g. Tailscale/VPN/DDNS/public IP) used automatically when local LAN host is unreachable
    val remoteHost: String? = null,
    val remotePort: Int? = null,
    // password is NOT stored in this data class — read/written via EncryptedCredentialStore
    val savedAt: Long
) {
    fun effectiveRemoteHost(): String = remoteHost?.trim().orEmpty()
    fun effectiveRemotePort(): Int = (remotePort ?: port).takeIf { it > 0 } ?: 445
}
