package com.clawbot.ai.flow

import android.content.Context
import android.content.ContextWrapper
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClawBotFlowRuntimeProviderTest {
    @Test
    fun `install keeps packaged runtime while update requests official refresh`() = runBlocking {
        val platform = RefreshRecordingPlatform()
        val provider = ClawBotFlowRuntimeProvider()

        runCatching { provider.install(TestContext, platform) }
        runCatching { provider.update(TestContext, platform) }

        assertEquals(listOf(false, true), platform.refreshRequests)
    }

    @Test
    fun `runtime upgrade preserves function store and removes stale temp file`() {
        val storeDirectory = Files.createTempDirectory("clawbot-flow-store-test").toFile()
        val store = storeDirectory.resolve("clawbot_flow.json").apply {
            writeText("{\"schema_version\":\"clawbot_flow.store.v2\"}")
        }
        val staleTemp = storeDirectory.resolve("clawbot_flow.json.tmp").apply {
            writeText("partial")
        }

        alignClawBotFlowStoreWithRuntime(storeDirectory, "runtime-fingerprint")

        assertTrue(store.isFile)
        assertEquals(
            "{\"schema_version\":\"clawbot_flow.store.v2\"}",
            store.readText(),
        )
        assertFalse(staleTemp.exists())
        assertEquals(
            "runtime-fingerprint",
            storeDirectory.resolve(".runtime_fingerprint").readText(),
        )
        storeDirectory.deleteRecursively()
    }

    @Test
    fun `bridge contract mismatch triggers packaged runtime recovery`() {
        assertTrue(
            isClawBotFlowRuntimeCompatibilityFailure(
                IllegalStateException("clawbot_flow_bridge_contract_mismatch:old")
            )
        )
        assertFalse(
            isClawBotFlowRuntimeCompatibilityFailure(
                IllegalStateException("clawbot_flow_tool_call_failed")
            )
        )
    }

    @Test
    fun `runtime completeness uses package owned runlog module`() {
        val manifest = ClawBotFlowRuntimeManifest(
            version = "test",
            protocol = "test",
            capabilities = setOf("initialize"),
            bridgeContractSha256 = "0".repeat(64),
            pythonVersion = "3.12",
            clawbotFlowCommit = "flow",
            clawbotFlowSourceSha256 = "1".repeat(64),
            clawbotFlowAdaptedSha256 = "3".repeat(64),
            clawbotTransferCommit = "transfer",
            clawbotTransferSourceSha256 = "2".repeat(64),
            clawbotTransferCheckpoint = "checkpoints/v9.npz",
            numpyVersion = "numpy",
            jsonRepairVersion = "json-repair",
        )

        val required = ClawBotFlowRuntimeProvider().requiredClawBotFlowRuntimePaths(manifest)

        assertTrue("scripts/runtime/python/clawbot_flow/runlog.py" in required)
        assertTrue(
            "scripts/runtime/python/schemas/oob/clawbot_flow_checker_rule.v2.json" in required
        )
        assertFalse(
            "scripts/runtime/python/schemas/oob/clawbot_flow_checker_rule.v1.json" in required
        )
        assertTrue(
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/page_embedding.py" in required
        )
        assertTrue(
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/unified_alignment.py" in required
        )
        assertTrue(
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/visual_descriptor.py" in required
        )
        assertFalse(
            "scripts/runtime/.runtime/omnitransfer/src/omnitransfer/numpy_matcher.py" in required
        )
        assertFalse("scripts/runtime/python/src/integrations/runlog.py" in required)
    }

    private class RefreshRecordingPlatform : ClawBotFlowPlatform {
        val refreshRequests = mutableListOf<Boolean>()

        override suspend fun startProcess(
            context: Context,
            command: String,
            environment: Map<String, String>,
        ): Process = error("not used")

        override suspend fun ensurePython(context: Context, expectedVersion: String) = Unit

        override suspend fun resolveRuntimeSkill(
            context: Context,
            refresh: Boolean,
        ): ClawBotFlowSkillLocation {
            refreshRequests += refresh
            error("stop after refresh observation")
        }

        override suspend fun bootstrapRuntimeSkill(
            context: Context,
            location: ClawBotFlowSkillLocation,
        ): ClawBotFlowSkillLocation = location

        override suspend fun reclaimRuntimeSkill(context: Context) = Unit

        override suspend fun completeJson(
            request: com.clawbot.ai.baselib.llm.ChatCompletionRequest,
        ): String = error("not used")
    }

    private object TestContext : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
    }
}
