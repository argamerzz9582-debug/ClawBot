package com.clawbot.ai.mcp

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

/**
 * MCP Network tool class
 */
object McpNetworkUtils {

    /**
     * Check if the device is currently in a network environment where access to the local area network is available.
     */
    fun isLanConnected(context: Context): Boolean {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = connectivity?.activeNetwork
        val capabilities = active?.let { connectivity.getNetworkCapabilities(it) }
        if (capabilities != null) {
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return true
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return true
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) && currentLanIp() != null) {
                return true
            }
        }
        return currentLanIp() != null
    }

    /**
     * Get the current LAN IP address
     */
    fun currentLanIp(): String? {
        val interfaces = runCatching {
            NetworkInterface.getNetworkInterfaces()
                ?.let { Collections.list(it) }
                .orEmpty()
        }.getOrDefault(emptyList())

        for (netIf in interfaces) {
            val interfaceUsable = runCatching {
                netIf.isUp && !netIf.isLoopback && !netIf.isVirtual
            }.getOrDefault(true)
            if (!interfaceUsable) continue

            val addresses = runCatching { Collections.list(netIf.inetAddresses) }
                .getOrDefault(emptyList())
            val lanAddress = addresses.firstOrNull { address ->
                !address.isLoopbackAddress &&
                    address is Inet4Address &&
                    isLanAddress(address.hostAddress)
            } as? Inet4Address
            if (lanAddress != null) {
                return lanAddress.hostAddress
            }
        }
        return null
    }

    /**
     * Check if it is a local area network address (including RFC1918 and Tailscale CGNAT)
     */
    fun isLanAddress(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val normalizedHost = host.trim().lowercase()

        if (normalizedHost == "localhost") return true
        if (normalizedHost == "127.0.0.1") return true
        if (normalizedHost == "::1" || normalizedHost == "[::1]") return true

        // RFC1918 Private Network Segment
        if (normalizedHost.startsWith("192.168.")) return true
        if (normalizedHost.startsWith("10.")) return true
        if (normalizedHost.startsWith("172.")) {
            val parts = normalizedHost.split(".")
            if (parts.size >= 2) {
                val second = parts[1].toIntOrNull()
                if (second != null && second in 16..31) return true
            }
        }

        // Tailscale / CGNAT network segment (100.64.0.0/10)
        if (normalizedHost.startsWith("100.")) {
            val parts = normalizedHost.split(".")
            if (parts.size >= 2) {
                val second = parts[1].toIntOrNull()
                if (second != null && second in 64..127) return true
            }
        }

        return false
    }
}
