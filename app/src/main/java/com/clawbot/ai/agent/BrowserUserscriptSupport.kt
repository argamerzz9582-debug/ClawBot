package com.clawbot.ai.agent

import java.util.Locale

data class BrowserUserscriptMetadata(
    val name: String,
    val description: String = "",
    val version: String = "",
    val matches: List<String> = emptyList(),
    val includes: List<String> = emptyList(),
    val excludes: List<String> = emptyList(),
    val runAt: String = "document-end",
    val grants: List<String> = emptyList(),
    val updateUrl: String? = null,
    val downloadUrl: String? = null
)

data class BrowserUserscriptInstallPreview(
    val metadata: BrowserUserscriptMetadata,
    val source: String,
    val sourceUrl: String? = null,
    val blockedGrants: List<String> = emptyList()
)

data class BrowserUserscriptMenuCommand(
    val commandId: String,
    val scriptId: Long,
    val title: String
)

object BrowserUserscriptSupport {
    val supportedGrants: Set<String> = setOf(
        "GM_addStyle",
        "GM_getValue",
        "GM_setValue",
        "GM_deleteValue",
        "GM_listValues",
        "GM_registerMenuCommand"
    )

    fun parseSource(
        source: String,
        sourceUrl: String? = null
    ): BrowserUserscriptInstallPreview {
        val metadataBlock = Regex(
            "//\\s*==UserScript==([\\s\\S]*?)//\\s*==/UserScript==",
            RegexOption.IGNORE_CASE
        ).find(source)?.groupValues?.getOrNull(1).orEmpty()
        val lines = metadataBlock.lines()
        val values = linkedMapOf<String, MutableList<String>>()
        lines.forEach { rawLine ->
            val line = rawLine.trim()
            if (!line.startsWith("//")) {
                return@forEach
            }
            val content = line.removePrefix("//").trim()
            if (!content.startsWith("@")) {
                return@forEach
            }
            val key = content.substringAfter("@").substringBefore(" ").trim()
            val value = content.substringAfter(" ", "").trim()
            if (key.isBlank()) {
                return@forEach
            }
            values.getOrPut(key) { mutableListOf() }.add(value)
        }
        val grants = values["grant"].orEmpty().filter { it.isNotBlank() }
        val blockedGrants = grants.filterNot { supportedGrants.contains(it) }
        val metadata = BrowserUserscriptMetadata(
            name = values["name"].orEmpty().firstOrNull().orEmpty().ifBlank {
                sourceUrl?.substringAfterLast('/')?.ifBlank { "Userscript" } ?: "Userscript"
            },
            description = values["description"].orEmpty().firstOrNull().orEmpty(),
            version = values["version"].orEmpty().firstOrNull().orEmpty(),
            matches = values["match"].orEmpty().filter { it.isNotBlank() },
            includes = values["include"].orEmpty().filter { it.isNotBlank() },
            excludes = values["exclude"].orEmpty().filter { it.isNotBlank() },
            runAt = values["run-at"].orEmpty().firstOrNull().orEmpty().ifBlank { "document-end" },
            grants = grants,
            updateUrl = values["updateURL"].orEmpty().firstOrNull()
                ?: values["updateUrl"].orEmpty().firstOrNull(),
            downloadUrl = values["downloadURL"].orEmpty().firstOrNull()
                ?: values["downloadUrl"].orEmpty().firstOrNull()
        )
        return BrowserUserscriptInstallPreview(
            metadata = metadata,
            source = source,
            sourceUrl = sourceUrl,
            blockedGrants = blockedGrants
        )
    }

    fun matchesUrl(
        script: BrowserUserscriptRecord,
        url: String
    ): Boolean {
        val normalizedUrl = url.trim()
        if (normalizedUrl.isBlank()) {
            return false
        }
        if (script.excludes.any { wildcardMatches(it, normalizedUrl) || matchRuleMatches(it, normalizedUrl) }) {
            return false
        }
        if (script.matches.any { matchRuleMatches(it, normalizedUrl) }) {
            return true
        }
        if (script.includes.any { wildcardMatches(it, normalizedUrl) }) {
            return true
        }
        return script.matches.isEmpty() && script.includes.isEmpty()
    }

    /**
     * Native authorization for userscript storage/menu bridge calls.
     * A call is honored only when the session token presented by the page is
     * bound (natively, at injection time) to the requested script id, the
     * script still exists and is enabled, and the tab's current page URL
     * matches the script's @match/@include rules. This keeps the exported
     * JavascriptInterface from serving arbitrary scriptIds to untrusted pages.
     */
    fun authorizeStorageAccess(
        requestedScriptId: Long?,
        boundScriptId: Long?,
        sessionToken: String,
        pageUrl: String,
        script: BrowserUserscriptRecord?
    ): Boolean {
        if (requestedScriptId == null || boundScriptId == null) return false
        if (boundScriptId != requestedScriptId) return false
        if (sessionToken.isBlank()) return false
        if (script == null || !script.enabled) return false
        val url = pageUrl.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        return matchesUrl(script, url)
    }

    /**
     * Pure-Kotlin JS string literal. Avoids org.json so the wrapper builder
     * works under plain JVM unit tests (android.jar stubs return null).
     */
    internal fun jsStringLiteral(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<' -> append("\\u003c")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    fun buildWrapperScript(
        script: BrowserUserscriptRecord,
        sessionToken: String
    ): String {
        val scriptIdLiteral = script.id.toString()
        val sourceLiteral = script.source
        val sessionTokenLiteral = jsStringLiteral(sessionToken)
        return """
            (function() {
                const source = ${jsStringLiteral(sourceLiteral)};
                const scriptId = $scriptIdLiteral;
                const sessionToken = $sessionTokenLiteral;
                if (!window.__clawbotUserscriptRuntime) {
                    window.__clawbotUserscriptRuntime = {
                        menus: {},
                        invokeMenu(commandId) {
                            const entry = this.menus[commandId];
                            if (entry && typeof entry.callback === 'function') {
                                entry.callback();
                                return true;
                            }
                            return false;
                        }
                    };
                    window.__clawbotInvokeUserscriptMenu = function(commandId) {
                        return window.__clawbotUserscriptRuntime.invokeMenu(commandId);
                    };
                }
                const bridge = window.ClawBotBrowserUserscriptBridge;
                const GM_addStyle = function(cssText) {
                    const style = document.createElement('style');
                    style.textContent = String(cssText || '');
                    (document.head || document.documentElement || document.body).appendChild(style);
                    return style;
                };
                const GM_getValue = function(key, defaultValue) {
                    const raw = bridge ? bridge.getValue(String(scriptId), String(sessionToken), String(key || '')) : null;
                    if (raw === null || raw === undefined || raw === '') {
                        return defaultValue;
                    }
                    try {
                        return JSON.parse(String(raw));
                    } catch (_) {
                        return raw;
                    }
                };
                const GM_setValue = function(key, value) {
                    if (!bridge) return;
                    bridge.setValue(String(scriptId), String(sessionToken), String(key || ''), JSON.stringify(value));
                };
                const GM_deleteValue = function(key) {
                    if (!bridge) return;
                    bridge.deleteValue(String(scriptId), String(sessionToken), String(key || ''));
                };
                const GM_listValues = function() {
                    if (!bridge) return [];
                    const raw = bridge.listValues(String(scriptId), String(sessionToken));
                    try {
                        return JSON.parse(String(raw || '[]'));
                    } catch (_) {
                        return [];
                    }
                };
                const GM_registerMenuCommand = function(title, callback) {
                    if (!bridge) return '';
                    const commandId = String(bridge.registerMenuCommand(String(scriptId), String(sessionToken), String(title || 'Menu')));
                    window.__clawbotUserscriptRuntime.menus[commandId] = {
                        title: String(title || 'Menu'),
                        callback: callback
                    };
                    return commandId;
                };
                try {
                    const runner = new Function(
                        'GM_addStyle',
                        'GM_getValue',
                        'GM_setValue',
                        'GM_deleteValue',
                        'GM_listValues',
                        'GM_registerMenuCommand',
                        source
                    );
                    runner(
                        GM_addStyle,
                        GM_getValue,
                        GM_setValue,
                        GM_deleteValue,
                        GM_listValues,
                        GM_registerMenuCommand
                    );
                } catch (error) {
                    if (bridge) {
                        bridge.log(String(scriptId), String(error && error.message ? error.message : error));
                    }
                }
            })();
        """.trimIndent()
    }

    private fun wildcardMatches(
        pattern: String,
        url: String
    ): Boolean {
        val normalizedPattern = pattern.trim()
        if (normalizedPattern.isBlank()) {
            return false
        }
        val regex = buildString {
            append("^")
            normalizedPattern.forEach { ch ->
                if (ch == '*') {
                    append(".*")
                } else {
                    append(Regex.escape(ch.toString()))
                }
            }
            append("$")
        }
        return Regex(regex, RegexOption.IGNORE_CASE).matches(url)
    }

    private fun matchRuleMatches(
        pattern: String,
        url: String
    ): Boolean {
        val value = pattern.trim()
        if (value.isBlank()) {
            return false
        }
        val normalized = value.replace("://", "§scheme§")
            .replace(".", "\\.")
            .replace("*", ".*")
            .replace("§scheme§", "://")
        return Regex("^$normalized$", RegexOption.IGNORE_CASE).matches(url)
    }

    fun downloadUrlForUpdate(script: BrowserUserscriptRecord): String? {
        return script.updateUrl?.takeIf { it.isNotBlank() }
            ?: script.downloadUrl?.takeIf { it.isNotBlank() }
            ?: script.sourceUrl?.takeIf { it.isNotBlank() }
    }

    fun toRecord(
        preview: BrowserUserscriptInstallPreview,
        scriptId: Long,
        now: Long,
        enabled: Boolean = true
    ): BrowserUserscriptRecord {
        return BrowserUserscriptRecord(
            id = scriptId,
            name = preview.metadata.name,
            description = preview.metadata.description,
            version = preview.metadata.version,
            source = preview.source,
            sourceUrl = preview.sourceUrl,
            updateUrl = preview.metadata.updateUrl,
            downloadUrl = preview.metadata.downloadUrl,
            matches = preview.metadata.matches,
            includes = preview.metadata.includes,
            excludes = preview.metadata.excludes,
            runAt = preview.metadata.runAt,
            grants = preview.metadata.grants,
            blockedGrants = preview.blockedGrants,
            enabled = enabled,
            createdAt = now,
            updatedAt = now
        )
    }

    fun isSupportedRunAt(value: String?): Boolean {
        val normalized = value?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return normalized == "document-end" || normalized.isBlank()
    }
}
