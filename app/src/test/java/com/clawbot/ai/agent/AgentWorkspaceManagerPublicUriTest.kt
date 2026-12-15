package com.clawbot.ai.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgentWorkspaceManagerPublicUriTest {
    @Test
    fun publicStoragePathRoundTripsThroughClawBotUri() {
        val uri = AgentWorkspaceManager.publicUriForStoragePath(
            "/storage/DCIM/Camera/demo.jpg"
        )

        assertEquals("clawbot://public/DCIM/Camera/demo.jpg", uri)
        assertEquals(
            "/storage/DCIM/Camera/demo.jpg",
            AgentWorkspaceManager.storagePathForPublicUri(uri!!)
        )
    }

    @Test
    fun publicStorageRootMapsToRootUriAndRejectsWorkspacePath() {
        assertEquals(
            "clawbot://public",
            AgentWorkspaceManager.publicUriForStoragePath("/storage")
        )
        assertEquals(
            "/storage",
            AgentWorkspaceManager.storagePathForPublicUri("clawbot://public")
        )
        assertNull(AgentWorkspaceManager.publicUriForStoragePath("/workspace/demo.txt"))
    }

    @Test
    fun resolvesAbsoluteClawBotPublicStorageUris() {
        assertEquals(
            "/storage/emulated/0/Pictures/demo.jpg",
            AgentWorkspaceManager.storagePathForPublicUri(
                "clawbot:///storage/emulated/0/Pictures/demo.jpg"
            )
        )
        assertEquals(
            "/storage/emulated/0/Pictures/demo.jpg",
            AgentWorkspaceManager.storagePathForPublicUri(
                "clawbot://storage/emulated/0/Pictures/demo.jpg"
            )
        )
        assertEquals(
            "/sdcard/Download/demo.txt",
            AgentWorkspaceManager.storagePathForPublicUri(
                "clawbot:///sdcard/Download/demo.txt"
            )
        )
    }
}
