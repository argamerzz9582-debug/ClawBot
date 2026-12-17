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
     * Check if it is a local area network address (including RFC1918, loopback,
     * IPv6 ULA/link-local, IPv4-mapped IPv6, and Tailscale CGNAT).
     *
     * Real device connection points are not always bare dotted quads: the
     * socket peer can arrive as `[::ffff:192.168.1.5]`, `fd00::1`,
     * `fe80::abcd%wlan0`, `host/192.168.1.5`, or with a trailing `:port`.
     * Missing any of those forms made valid local requests fail the LAN gate
     * with "Access denied" before the token was ever checked.
     */
    fun isLanAddress(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        var normalizedHost = host.trim().lowercase()

        // Zone id (fe80::1%wlan0) carries interface scope, not address class.
        normalizedHost = normalizedHost.substringBefore('%')
        // Bracketed IPv6 ([::1], [fd00::1]).
        if (normalizedHost.startsWith("[")) {
            val end = normalizedHost.indexOf(']')
            if (end > 0) normalizedHost = normalizedHost.substring(1, end)
        }
        // InetAddress.toString() style "hostname/1.2.3.4".
        if ('/' in normalizedHost) {
            normalizedHost = normalizedHost.substringAfterLast('/')
        }
        // Bare "1.2.3.4:port" (never a valid IPv6 form — IPv6 has many colons).
        if (normalizedHost.count { it == ':' } == 1 && normalizedHost.contains('.')) {
            normalizedHost = normalizedHost.substringBefore(':')
        }
        if (normalizedHost.isBlank()) return false

        if (normalizedHost == "localhost") return true
        if (normalizedHost == "127.0.0.1") return true
        if (normalizedHost == "::1") return true

        // IPv4-mapped IPv6: unwrap and classify the embedded IPv4 address
        // instead of failing every dual-stack socket peer.
        ipv4FromMappedIpv6(normalizedHost)?.let { embedded ->
            return isLanAddress(embedded)
        }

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

        // IPv6 link-local fe80::/10 (Android peers on the local link).
        // ':' is required so hostnames that merely start with these letters
        // (e.g. "fcdn.example", "feb.example") can never classify as local.
        if (':' in normalizedHost && (
            normalizedHost.startsWith("fe8") || normalizedHost.startsWith("fe9") ||
                normalizedHost.startsWith("fea") || normalizedHost.startsWith("feb")
            )
        ) {
            return true
        }
        // IPv6 unique local addresses fc00::/7 (fd00::/8 and fc00::/8).
        if (':' in normalizedHost &&
            (normalizedHost.startsWith("fc") || normalizedHost.startsWith("fd"))
        ) {
            return true
        }

        return false
    }

    /**
     * Extracts the dotted-quad IPv4 embedded in an IPv4-mapped IPv6 literal
     * (`::ffff:a.b.c.d` or `0:0:0:0:0:ffff:xxxx:yyyy`), or null when the
     * value is not an IPv4-mapped form.
     */
    private fun ipv4FromMappedIpv6(host: String): String? {
        val prefix = "::ffff:"
        if (host.startsWith(prefix)) {
            val embedded = host.removePrefix(prefix)
            if (embedded.contains('.') && embedded.count { it == ':' } == 0) {
                return embedded
            }
            // Fall through: ::ffff:xxxx:yyyy (hex groups, no dots).
            return hexGroupsToDotted(embedded)
        }
        val groups = host.split(':')
        if (groups.size == 8 &&
            groups[0] == "0" && groups[1] == "0" && groups[2] == "0" &&
            groups[3] == "0" && groups[4] == "0" && groups[5] == "ffff"
        ) {
            return hexGroupsToDotted("${groups[6]}:${groups[7]}")
        }
        return null
    }

    private fun hexGroupsToDotted(value: String): String? {
        val halves = value.split(':')
        if (halves.size != 2) return null
        val high = halves[0].toIntOrNull(16) ?: return null
        val low = halves[1].toIntOrNull(16) ?: return null
        if (high !in 0..0xFFFF || low !in 0..0xFFFF) return null
        return "${high shr 8}.${high and 0xFF}.${low shr 8}.${low and 0xFF}"
    }
}
