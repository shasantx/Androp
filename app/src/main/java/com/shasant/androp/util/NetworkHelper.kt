package com.shasant.androp.util

import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

data class LocalEndpoint(
    val ipAddress: String,
    val interfaceName: String,
    val isHotspot: Boolean
)

object NetworkHelper {

    fun findLocalEndpoint(): LocalEndpoint? {
        val candidates = mutableListOf<LocalEndpoint>()
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces() }.getOrNull() ?: return null

        while (interfaces.hasMoreElements()) {
            val iface = interfaces.nextElement()
            if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
            val name = iface.name.lowercase(Locale.US)
            if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") || name.startsWith("dummy")) {
                continue
            }

            val addrs = iface.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    val ip = addr.hostAddress ?: continue
                    val isHotspot = name.startsWith("ap") || name.startsWith("swlan") || ip.startsWith("192.168.43.")
                    candidates.add(LocalEndpoint(ip, name, isHotspot))
                }
            }
        }

        return candidates.sortedByDescending { ep ->
            when {
                ep.interfaceName.startsWith("wlan") -> 100
                ep.isHotspot -> 90
                ep.interfaceName.startsWith("eth") -> 80
                else -> 50
            }
        }.firstOrNull()
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun formatSpeed(bytesPerSec: Long): String {
        return "${formatBytes(bytesPerSec)}/s"
    }
}
