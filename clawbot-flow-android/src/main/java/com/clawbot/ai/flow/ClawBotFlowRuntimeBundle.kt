package com.clawbot.ai.flow

import java.io.File
import java.io.InputStream
import java.util.Properties

data class ClawBotFlowRuntimeManifest(
    val version: String,
    val protocol: String,
    val capabilities: Set<String>,
    val bridgeContractSha256: String,
    val pythonVersion: String,
    val clawbotFlowCommit: String,
    val clawbotFlowSourceSha256: String,
    val clawbotFlowAdaptedSha256: String,
    val clawbotTransferCommit: String,
    val clawbotTransferSourceSha256: String,
    val clawbotTransferCheckpoint: String,
    val numpyVersion: String,
    val jsonRepairVersion: String,
)

fun parseClawBotFlowRuntimeManifest(input: InputStream): ClawBotFlowRuntimeManifest {
    val properties = Properties().apply { input.use(::load) }
    fun required(name: String): String = properties.getProperty(name)
        ?.trim()
        ?.takeIf(String::isNotEmpty)
        ?: error("clawbot_flow_runtime_manifest_missing:$name")
    val version = required("runtime.version")
    require(version.matches(Regex("[A-Za-z0-9._-]+"))) { "clawbot_flow_runtime_version_invalid" }
    fun sourceSha256(name: String): String = required(name).lowercase().also { value ->
        require(value.matches(Regex("[a-f0-9]{64}"))) {
            "clawbot_flow_runtime_source_sha256_invalid:$name"
        }
    }
    val capabilities = required("runtime.capabilities")
        .split(',')
        .map(String::trim)
        .filter(String::isNotEmpty)
        .toSet()
    require(capabilities.isNotEmpty()) { "clawbot_flow_runtime_capabilities_invalid" }
    val clawbotTransferCheckpoint = required("omnitransfer.checkpoint")
    require(
        !clawbotTransferCheckpoint.startsWith('/') &&
            ".." !in clawbotTransferCheckpoint.split('/'),
    ) { "clawbot_flow_runtime_checkpoint_path_invalid" }
    return ClawBotFlowRuntimeManifest(
        version = version,
        protocol = required("runtime.protocol"),
        capabilities = capabilities,
        bridgeContractSha256 = sourceSha256("bridge.contract.sha256"),
        pythonVersion = required("runtime.python"),
        clawbotFlowCommit = required("clawbot_flow.commit"),
        clawbotFlowSourceSha256 = sourceSha256("clawbot_flow.source.sha256"),
        clawbotFlowAdaptedSha256 = sourceSha256("clawbot_flow.adapted.sha256"),
        clawbotTransferCommit = required("omnitransfer.commit"),
        clawbotTransferSourceSha256 = sourceSha256("omnitransfer.source.sha256"),
        clawbotTransferCheckpoint = clawbotTransferCheckpoint,
        numpyVersion = required("numpy.version"),
        jsonRepairVersion = required("json_repair.version"),
    )
}
