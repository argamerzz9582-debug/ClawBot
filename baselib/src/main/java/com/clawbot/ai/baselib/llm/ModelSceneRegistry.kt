package com.clawbot.ai.baselib.llm

import android.content.Context
import com.clawbot.ai.baselib.R
import com.clawbot.ai.baselib.i18n.AppLanguageMode
import com.clawbot.ai.baselib.i18n.AppLocaleManager
import com.clawbot.ai.baselib.util.ClawBotLog
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Scene Configuration Registry: sceneId -> (model + prompt)
 * 
 * Each scene is bound:
 * - model: The model name used
 * - prompt: Prompt template (optional)
 * - description: Description of the scene
 *
 * Configuration priority (from high to low):
 * 1. built-in JSON file (res/raw/model_scenes_default.json, local priority)
 * 2. remote configuration (only fills in scenes that do not exist locally)
 */
object ModelSceneRegistry {
    private const val TAG = "ModelSceneRegistry"
    private const val SCENE_PREFIX = "scene."

    private val gson = Gson()
    private var applicationContext: Context? = null

    enum class SceneTransport(val wireValue: String) {
        CONVERSATION_CHAT("conversation_chat"),
        OPENAI_COMPATIBLE("openai_compatible");

        companion object {
            fun fromRaw(raw: Any?): SceneTransport? {
                val normalized = (raw as? String)?.trim()?.lowercase().orEmpty()
                return entries.firstOrNull { it.wireValue == normalized }
            }
        }
    }

    enum class ResponseParser(val wireValue: String) {
        TEXT_CONTENT("text_content");

        companion object {
            fun fromRaw(raw: Any?): ResponseParser? {
                val normalized = (raw as? String)?.trim()?.lowercase().orEmpty()
                return entries.firstOrNull { it.wireValue == normalized }
            }
        }
    }

    enum class SceneSource(val wireValue: String) {
        BUILTIN("builtin"),
        REMOTE_FILL("remote_fill"),
        USER_OVERRIDE("user_override")
    }

    data class SceneInfo(
        val model: String,
        val prompt: String? = null,
        val description: String? = null,
        val promptI18n: Map<String, String> = emptyMap(),
        val descriptionI18n: Map<String, String> = emptyMap(),
        val transport: SceneTransport? = null,
        val responseParser: ResponseParser? = null,
        val inheritsModelFrom: String? = null,
        val overrideGroup: String? = null
    )

    data class SceneRuntimeProfile(
        val sceneId: String,
        val model: String,
        val prompt: String? = null,
        val description: String? = null,
        val transport: SceneTransport,
        val responseParser: ResponseParser,
        val overrideGroup: String? = null,
        val configSource: SceneSource,
        val modelSource: SceneSource,
        val inheritsModelFrom: String? = null
    )

    /**
     * Initialization (must be called in Application.onCreate)
     * Open source version uses only local built-in configurations
     */
    fun init(context: Context) {
        applicationContext = context.applicationContext
        ClawBotLog.d(TAG, "ModelSceneRegistry (builtin only)")
    }

    /**
     * The reserved field is only used to compatibility with older interfaces, and the open source version does not enable remote scene configuration.
     */
    private var remoteSceneMap: Map<String, SceneInfo>? = null

    /**
     * Built-in scene configuration mapping table (loaded from JSON, local priority)
     */
    private val builtinSceneMap: Map<String, SceneInfo> by lazy {
        loadBuiltinScenes()
    }

    /**
     * Load the built-in configuration from res/raw/model_scenes_default.json
     */
    private fun loadBuiltinScenes(): Map<String, SceneInfo> {
        return try {
            val context = applicationContext
            if (context == null) {
                ClawBotLog.e(TAG, "ApplicationContext Uninitialized, unable to load built-in configuration")
                return emptyMap()
            }

            // Keep a compile-time resource reference so Release resource
            // shrinking can prove that the built-in scene catalog is used.
            val inputStream =
                context.resources.openRawResource(R.raw.model_scenes_default)
            val json = inputStream.bufferedReader().use { it.readText() }
            
            // Analyze JSON
            val rawMap = gson.fromJson<Map<String, Map<String, Any?>>>(
                json,
                object : TypeToken<Map<String, Map<String, Any?>>>() {}.type
            )

            // Convert to SceneInfo
            val sceneMap = mutableMapOf<String, SceneInfo>()
            rawMap.forEach { (sceneId, config) ->
                val sceneInfo = parseSceneInfo(sceneId, config)
                if (sceneInfo != null) {
                    sceneMap[sceneId] = sceneInfo
                } else {
                    ClawBotLog.w(TAG, "Built-in scenario $sceneId missing valid model fields, skip")
                }
            }

            ClawBotLog.i(TAG, "✅ The built-in configuration is loaded successfully, with a total of ${sceneMap.size} scenarios")
            sceneMap

        } catch (e: Exception) {
            ClawBotLog.e(TAG, "❌ Loading the built-in configuration fails with the empty configuration", e)
            emptyMap()
        }
    }

    /**
     * Updating Remote Configuration
     * @param remoteConfig Map for remote configuration, key for sceneId, value for Map containing model/prompt/description
     * 
     */
    @Synchronized
    fun updateFromRemoteConfig(remoteConfig: Map<String, Map<String, Any?>>?) {
        // OSS: ignore remote scene config and keep builtin-only behavior.
        remoteSceneMap = null
        ClawBotLog.i(TAG, "Ignore remote scene configuration, open source version only uses built-in configuration")
    }

    /**
     * Clear remote configuration and restore the built-in JSON configuration
     */
    @Synchronized
    fun clearRemoteConfig() {
        remoteSceneMap = null
        ClawBotLog.i(TAG, "Cleared remote scene status (open source version only with built-in configuration)")
    }

    /**
     * Check if you are using remote configuration
     */
    fun isUsingRemoteConfig(): Boolean {
        return false
    }

    /**
     * Get complete information about the scene
     * Find the strategy:
     * 1. Built-in configuration priority
     * 2. Remote configuration fill-up
     */
    fun get(sceneId: String): SceneInfo? {
        val profile = getRuntimeProfile(sceneId) ?: return null
        return SceneInfo(
            model = profile.model,
            prompt = profile.prompt,
            description = profile.description,
            promptI18n = emptyMap(),
            descriptionI18n = emptyMap(),
            transport = profile.transport,
            responseParser = profile.responseParser,
            inheritsModelFrom = profile.inheritsModelFrom,
            overrideGroup = profile.overrideGroup
        )
    }

    fun isSceneId(sceneIdOrModel: String?): Boolean {
        return sceneIdOrModel?.trim()?.startsWith(SCENE_PREFIX) == true
    }

    fun getRuntimeProfile(sceneId: String): SceneRuntimeProfile? {
        return resolveRuntimeProfile(
            sceneId = sceneId,
            builtinScenes = builtinSceneMap,
            remoteScenes = null
        )
    }

    fun listRuntimeProfiles(): List<SceneRuntimeProfile> {
        val allSceneIds = builtinSceneMap.keys.sorted()
        return allSceneIds.mapNotNull(::getRuntimeProfile)
    }

    internal fun resolveRuntimeProfileForTesting(
        sceneId: String,
        builtinScenes: Map<String, SceneInfo>,
        remoteScenes: Map<String, SceneInfo>? = null
    ): SceneRuntimeProfile? {
        return resolveRuntimeProfile(
            sceneId = sceneId,
            builtinScenes = builtinScenes,
            remoteScenes = remoteScenes
        )
    }

    private data class SceneLookup(
        val sceneInfo: SceneInfo,
        val source: SceneSource
    )

    private fun resolveRuntimeProfile(
        sceneId: String,
        builtinScenes: Map<String, SceneInfo>,
        remoteScenes: Map<String, SceneInfo>?
    ): SceneRuntimeProfile? {
        return resolveRuntimeProfileInternal(
            sceneId = sceneId,
            builtinScenes = builtinScenes,
            remoteScenes = remoteScenes,
            visited = mutableSetOf()
        )
    }

    private fun resolveRuntimeProfileInternal(
        sceneId: String,
        builtinScenes: Map<String, SceneInfo>,
        remoteScenes: Map<String, SceneInfo>?,
        visited: MutableSet<String>
    ): SceneRuntimeProfile? {
        if (!visited.add(sceneId)) {
            ClawBotLog.w(TAG, "Detects scene Inheritance loop: ${visited.joinToString(" -> ")} -> $sceneId")
            return null
        }

        val lookup = findScene(sceneId, builtinScenes, remoteScenes)
        if (lookup == null) {
            visited.remove(sceneId)
            return null
        }

        val baseScene = lookup.sceneInfo
        val parentProfile = baseScene.inheritsModelFrom
            ?.takeIf { it.isNotBlank() }
            ?.let {
                resolveRuntimeProfileInternal(
                    sceneId = it,
                    builtinScenes = builtinScenes,
                    remoteScenes = remoteScenes,
                    visited = visited
                )
            }

        val transport = baseScene.transport
            ?: parentProfile?.transport
            ?: defaultTransportForScene(sceneId)
        val parser = baseScene.responseParser
            ?: parentProfile?.responseParser
            ?: defaultParserForScene(sceneId)
        val overrideGroup = baseScene.overrideGroup
            ?: parentProfile?.overrideGroup
            ?: defaultOverrideGroupForScene(sceneId)
        val inheritedModel = parentProfile?.model
        val effectiveModelBeforeOverride = if (!baseScene.inheritsModelFrom.isNullOrBlank() && !inheritedModel.isNullOrBlank()) {
            inheritedModel
        } else {
            baseScene.model
        }
        val configSource = lookup.source
        val inheritedModelSource = parentProfile?.modelSource
        val baseModelSource = if (!baseScene.inheritsModelFrom.isNullOrBlank() && inheritedModelSource != null) {
            inheritedModelSource
        } else {
            lookup.source
        }

        visited.remove(sceneId)
        return SceneRuntimeProfile(
            sceneId = sceneId,
            model = effectiveModelBeforeOverride,
            prompt = resolveLocalizedValue(
                single = baseScene.prompt,
                localized = baseScene.promptI18n
            ),
            description = resolveLocalizedValue(
                single = baseScene.description,
                localized = baseScene.descriptionI18n
            ),
            transport = transport,
            responseParser = parser,
            overrideGroup = overrideGroup,
            configSource = configSource,
            modelSource = baseModelSource,
            inheritsModelFrom = baseScene.inheritsModelFrom
        )
    }

    private fun findScene(
        sceneId: String,
        builtinScenes: Map<String, SceneInfo>,
        remoteScenes: Map<String, SceneInfo>?
    ): SceneLookup? {
        builtinScenes[sceneId]?.let {
            return SceneLookup(it, SceneSource.BUILTIN)
        }
        remoteScenes?.get(sceneId)?.let {
            return SceneLookup(it, SceneSource.REMOTE_FILL)
        }
        return null
    }

    private fun parseSceneInfo(sceneId: String, config: Map<String, Any?>): SceneInfo? {
        val rawModel = (config["model"] as? String)?.trim().orEmpty()
        val inheritsModelFrom = (config["inherits_model_from"] as? String)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val model = when {
            rawModel.isNotEmpty() -> rawModel
            sceneId == SceneVoiceConfigStore.SCENE_ID ||
                sceneId == "scene.dispatch.model" ||
                inheritsModelFrom != null -> ""
            else -> return null
        }
        return SceneInfo(
            model = model,
            prompt = config["prompt"] as? String,
            description = config["description"] as? String,
            promptI18n = readLocalizedMap(config["prompt_i18n"]),
            descriptionI18n = readLocalizedMap(config["description_i18n"]),
            transport = SceneTransport.fromRaw(config["transport"]),
            responseParser = ResponseParser.fromRaw(config["response_parser"]),
            inheritsModelFrom = inheritsModelFrom,
            overrideGroup = (config["override_group"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    private fun readLocalizedMap(raw: Any?): Map<String, String> {
        val value = raw as? Map<*, *> ?: return emptyMap()
        return value.entries.mapNotNull { (key, item) ->
            val normalizedKey = key?.toString()?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val normalizedValue = item?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            normalizedKey to normalizedValue
        }.toMap()
    }

    private fun resolveLocalizedValue(
        single: String?,
        localized: Map<String, String>
    ): String? {
        if (localized.isEmpty()) {
            return single
        }
        val context = applicationContext
        val locale = if (context != null) {
            AppLocaleManager.resolvePromptLocale(context)
        } else {
            AppLocaleManager.resolvePromptLocale(
                mode = AppLanguageMode.SYSTEM,
                systemLocale = java.util.Locale.getDefault()
            )
        }
        return localized[locale.tag]
            ?: localized[locale.locale.language]
            ?: localized["en-US"]
            ?: single
    }

    private fun defaultTransportForScene(sceneId: String): SceneTransport {
        return when (sceneId) {
            "scene.voice",
            "scene.dispatch.model",
            "scene.compactor.context.chat",
            "scene.memory.embedding",
            "scene.memory.rollup" -> SceneTransport.OPENAI_COMPATIBLE
            else -> SceneTransport.OPENAI_COMPATIBLE
        }
    }

    private fun defaultParserForScene(sceneId: String): ResponseParser {
        return when (sceneId) {
            "scene.compactor.context.chat",
            "scene.memory.embedding",
            "scene.memory.rollup",
            "scene.voice",
            "scene.dispatch.model" -> ResponseParser.TEXT_CONTENT
            else -> ResponseParser.TEXT_CONTENT
        }
    }

    private fun defaultOverrideGroupForScene(@Suppress("UNUSED_PARAMETER") sceneId: String): String? =
        null

    /**
     * Analyze the scene ID as the model name
     * - If the entry is known sceneId: Returns the true model in the configuration
     * - is mandatory to use the scene.xxx format, and it is not allowed to pass directly to the naked model name.
     */
    fun resolveModel(sceneIdOrModel: String?): String {
        if (sceneIdOrModel.isNullOrBlank()) return ""
        val input = sceneIdOrModel.trim()
        
        // Compulsory check: Must be in the scene. The Beginning
        if (!input.startsWith(SCENE_PREFIX)) {
            val errorMsg = """
                ❌ Invalid model format: '$input'
                
                You MUST use scene.xxx format instead of raw model names.
                
                Examples:
                  ✅ scene.dispatch.model
                  ❌ qwen-plus (raw model name - NOT allowed)
            
            Available scenes: check ModelSceneRegistry (BUILTIN JSON config)
            """.trimIndent()
            
            ClawBotLog.e(TAG, errorMsg)
            throw IllegalArgumentException(errorMsg)
        }
        
        val profile = getRuntimeProfile(input)
        if (profile != null) return profile.model

        // If it is a scene. Start but not configured, throw an error
        // List all the available scenarios (remote + built-in)
        val allAvailableScenes = builtinSceneMap.keys
        val errorMsg = """
            ❌ Unknown scene ID: '$input'
            
            This scene is not configured in ModelSceneRegistry.
            
            Please check:
            1. Spelling is correct
            2. Scene is defined in ModelSceneRegistry (BUILTIN JSON config)
            
            Available scenes (${allAvailableScenes.size} total):
            ${allAvailableScenes.sorted().joinToString("\n") { "  - $it" }}
        """.trimIndent()
        
        ClawBotLog.e(TAG, errorMsg)
        throw IllegalArgumentException(errorMsg)
    }

    /**
     * Get a prompt template for the scene
     */
    fun getPrompt(sceneId: String): String? {
        return getRuntimeProfile(sceneId)?.prompt
    }

    /**
     * Rendering Prompt Template (Replace the placeholder)
     * 
     * @param template string with placeholder in {{KEY}} format
     * @param replacements Replaced mapping, key does not need to contain {{}}
     * @return The rendered string
     */
    fun renderPrompt(template: String, replacements: Map<String, String>): String {
        var rendered = template
        replacements.forEach { (key, value) ->
            rendered = rendered.replace("{{$key}}", value)
        }
        return rendered
    }

    /**
     * Simplified version: Replacement of a single placeholder
     */
    fun renderPrompt(template: String, prompt: String): String {
        return renderPrompt(template, mapOf("PROMPT" to prompt))
    }

    /**
     * Get the scene description
     */
    fun getDescription(sceneId: String): String? {
        return getRuntimeProfile(sceneId)?.description
    }
}
