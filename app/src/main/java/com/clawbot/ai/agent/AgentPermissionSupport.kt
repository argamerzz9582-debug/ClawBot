package com.clawbot.ai.agent

/**
 * Canonical permission IDs and English labels shared by tool handlers and the
 * chat authorization UI. Unicode-escaped aliases keep persisted/pre-upgrade
 * Chinese labels readable without using prose as a new wire identifier.
 */
private data class AgentPermissionSpec(
    val id: String,
    val displayName: String,
    val legacyAliases: List<String> = emptyList(),
)

private val agentPermissionSpecs = listOf(
    AgentPermissionSpec(
        id = "accessibility",
        displayName = "Accessibility Permission",
        legacyAliases = listOf(
            "\u65e0\u969c\u788d\u6743\u9650",
            "Android GUI \u65e0\u969c\u788d\u6743\u9650",
            "Android GUI Accessibility permission",
            "Accessibility",
        ),
    ),
    AgentPermissionSpec(
        id = "overlay",
        displayName = "Overlay Permission",
        legacyAliases = listOf("\u60ac\u6d6e\u7a97\u6743\u9650", "Overlay"),
    ),
    AgentPermissionSpec(
        id = "installed_apps",
        displayName = "Installed Apps Access",
        legacyAliases = listOf(
            "\u5e94\u7528\u5217\u8868\u8bfb\u53d6\u6743\u9650",
            "Installed Apps Permission",
        ),
    ),
    AgentPermissionSpec(
        id = "shizuku",
        displayName = "Shizuku Permission",
        legacyAliases = listOf("Shizuku \u6743\u9650"),
    ),
    AgentPermissionSpec(
        id = "workspace_storage",
        displayName = "Built-in workspace",
        legacyAliases = listOf("\u5185\u7f6e workspace"),
    ),
    AgentPermissionSpec(
        id = "public_storage",
        displayName = "Public Storage Access",
        legacyAliases = listOf("\u516c\u5171\u6587\u4ef6\u8bbf\u95ee"),
    ),
)

private val permissionIdByAlias: Map<String, String> = buildMap {
    for (spec in agentPermissionSpecs) {
        put(spec.id, spec.id)
        put(spec.displayName, spec.id)
        for (alias in spec.legacyAliases) {
            put(alias, spec.id)
        }
    }
}

private val permissionDisplayById: Map<String, String> =
    agentPermissionSpecs.associate { it.id to it.displayName }

internal fun canonicalAgentPermissionId(value: String): String? =
    permissionIdByAlias[value.trim()]

internal fun canonicalAgentPermissionName(value: String): String {
    val trimmed = value.trim()
    val id = canonicalAgentPermissionId(trimmed)
    return permissionDisplayById[id] ?: trimmed
}

internal fun resolveAgentPermissionIds(missing: List<String>): List<String> =
    missing.mapNotNull(::canonicalAgentPermissionId).distinct()
