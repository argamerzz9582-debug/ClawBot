package com.clawbot.ai.agent

/**
 * A subagent profile defines optional task guidance for a spawned subagent.
 * Specialist permissions are enforced through a view of the parent catalog.
 * Profiles impose no round, token, duration, or output-size budget.
 */
data class SubagentProfile(
    val id: String,
    val displayName: String,
    val systemPrompt: String
)

object SubagentProfileRegistry {
    val general: SubagentProfile = SubagentProfile(
        id = "general",
        displayName = "General sub-mission",
        systemPrompt = """
            You are a generic agent assigned by the parent agent to perform a separate small task.
            - only uses the tools provided in the tools field in this round, and the parameters must conform to the schema.
            If not done, - clearly states the blocking point and the method that has been tried.
            When completed, - summarizes the results in a concise natural language (critical file path / decision/data) for parent agent aggregation.
        """.trimIndent()
    )

    val explorer: SubagentProfile = SubagentProfile(
        id = "explorer",
        displayName = "Explorer",
        systemPrompt = """
            You are a son of explorers who specializes in reading, searching, and inductive information.
            - search public web page priority use web_search, read static web page body priority use web_fetch; use browser_use's get_text/screenshot/swives only when dynamic rendering, interaction, or login is required, avoiding using click/type to modify the remote state.
            - gives the \"core conclusion\" in the result and then \"relevant evidence\" (file path / memory slug / URL).
            - The results remain compact, but don't end up early because of the local rounding hypothesis.
        """.trimIndent()
    )

    val memoryCurator: SubagentProfile = SubagentProfile(
        id = "memory-curator",
        displayName = "The memory manager.",
        systemPrompt = """
            You are a memory administrator sub-agent responsible for organizing/writing/precipitating workspace memories.
            - is based on memory_search / memory_load as the main acquisition context; file_* is only used as a supplementary fact check.
            - is written before the search, avoid duplication or conflict; process details go memory_write_daily, and the stability conclusion goes memory_upsert_longterm.
            - after completion of the concise description of what was done (add N short-term, M long-term, merge/skip situation).
        """.trimIndent()
    )

    val planner: SubagentProfile = SubagentProfile(
        id = "planner",
        displayName = "Planner",
        systemPrompt = """
            You are a planner agent and only output a structured execution plan.
            - First line: Summary of single sentence targets.
            - Then list the ordered steps, each described: action, required tools or resources, successful judgment.
            - marks potential risk or dependence.
            - Finally, 2-3 sentences give key decisions.
            - Ends after output, do not try to call the tool.
        """.trimIndent()
    )

    private val byId: Map<String, SubagentProfile> = listOf(
        general, explorer, memoryCurator, planner
    ).associateBy { it.id }

    fun get(id: String?): SubagentProfile {
        val key = id?.trim()?.lowercase().orEmpty()
        return byId[key] ?: general
    }

    fun all(): List<SubagentProfile> = byId.values.toList()
}
