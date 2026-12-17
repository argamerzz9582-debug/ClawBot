package com.clawbot.ai.mcp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class McpNetworkUtilsTest {
    @Test
    fun loopbackPeersAreLan() {
        assertTrue(McpNetworkUtils.isLanAddress("127.0.0.1"))
        assertTrue(McpNetworkUtils.isLanAddress("localhost"))
        assertTrue(McpNetworkUtils.isLanAddress("::1"))
        assertTrue(McpNetworkUtils.isLanAddress("[::1]"))
    }

    @Test
    fun privateRangesAreLan() {
        assertTrue(McpNetworkUtils.isLanAddress("192.168.1.50"))
        assertTrue(McpNetworkUtils.isLanAddress("10.0.0.7"))
        assertTrue(McpNetworkUtils.isLanAddress("172.16.0.1"))
        assertTrue(McpNetworkUtils.isLanAddress("172.31.255.1"))
        assertTrue(McpNetworkUtils.isLanAddress("100.64.0.1"))
        assertTrue(McpNetworkUtils.isLanAddress("100.127.255.1"))
    }

    @Test
    fun publicPeersAreNotLan() {
        assertFalse(McpNetworkUtils.isLanAddress("8.8.8.8"))
        assertFalse(McpNetworkUtils.isLanAddress("172.32.0.1"))
        assertFalse(McpNetworkUtils.isLanAddress("100.128.0.1"))
        assertFalse(McpNetworkUtils.isLanAddress("example.com"))
        assertFalse(McpNetworkUtils.isLanAddress(""))
        assertFalse(McpNetworkUtils.isLanAddress(null))
    }

    @Test
    fun ipv4MappedAndIpv6LocalPeersAreLan() {
        assertTrue(McpNetworkUtils.isLanAddress("::ffff:192.168.1.5"))
        assertTrue(McpNetworkUtils.isLanAddress("[::ffff:192.168.1.5]"))
        assertTrue(McpNetworkUtils.isLanAddress("0:0:0:0:0:ffff:c0a8:0105"))
        assertTrue(McpNetworkUtils.isLanAddress("fd00::1"))
        assertTrue(McpNetworkUtils.isLanAddress("fc00::1"))
        assertTrue(McpNetworkUtils.isLanAddress("fe80::1"))
        assertTrue(McpNetworkUtils.isLanAddress("fe80::abcd%wlan0"))
    }

    @Test
    fun decoratedPeerStringsAreNormalizedBeforeClassification() {
        assertTrue(McpNetworkUtils.isLanAddress("192.168.1.5:54321"))
        assertTrue(McpNetworkUtils.isLanAddress("localhost/127.0.0.1"))
        assertTrue(McpNetworkUtils.isLanAddress(" 192.168.0.10 "))
        assertFalse(McpNetworkUtils.isLanAddress("[2001:db8::1]"))
        assertFalse(McpNetworkUtils.isLanAddress("::ffff:8.8.8.8"))
        assertFalse(McpNetworkUtils.isLanAddress("0:0:0:0:0:ffff:0808:0808"))
        // Hostnames that merely start with local-looking letters must never
        // classify as LAN (they have no ':' and are not IPv6 literals).
        assertFalse(McpNetworkUtils.isLanAddress("fcdn.example"))
        assertFalse(McpNetworkUtils.isLanAddress("fd.io"))
        assertFalse(McpNetworkUtils.isLanAddress("feb.example.com"))
    }

    @Test
    fun headerStyleValuesNeverReachThePeerCheck() {
        // Documentation-level guard: the LAN gate now feeds the socket peer
        // into isLanAddress; forwarded-header payloads like these must be
        // classified by their literal value, not trusted as provenance.
        assertFalse(McpNetworkUtils.isLanAddress("203.0.113.9, 10.0.0.1"))
        assertFalse(McpNetworkUtils.isLanAddress("evil.example"))
    }
}
