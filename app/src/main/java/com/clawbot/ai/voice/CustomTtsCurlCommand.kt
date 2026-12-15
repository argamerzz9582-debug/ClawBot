package com.clawbot.ai.voice

import com.clawbot.ai.baselib.llm.SceneVoiceConfigStore

/**
 * parse the user-pasted custom TTS `curl` command.
 *
 * Design goal: to maintain pure logic, do not rely on okhttp / Android, convenient unit testing. Caller (Play Manager)
 * Responsible for building actual OkHttp requests based on [ParsedCurl].
 *
 * Agree: The command [SceneVoiceConfigStore.TEXT_PLACEHOLDER] (i.e. `{{text}}`) will be sent before it is sent.
 * Replaced with the text to be synthesized, the JSON string is afrived to fit the writing of `"input": "{{text}}"` in the document.
 */
object CustomTtsCurlCommand {

    data class ParsedCurl(
        val url: String,
        val method: String,
        val headers: List<Pair<String, String>>,
        val body: String?
    )

    /** Replace the `{{text}}` placeholder in the command with the to-synthetic text after the JSON escape. */
    fun substituteText(command: String, text: String): String {
        return command.replace(SceneVoiceConfigStore.TEXT_PLACEHOLDER, jsonEscape(text))
    }

    /** Analyze the curl command and extract URL, methods, request headers, and the request body. */
    fun parse(command: String): ParsedCurl {
        val tokens = tokenize(command)
        var url: String? = null
        var method: String? = null
        val headers = mutableListOf<Pair<String, String>>()
        val bodyParts = mutableListOf<String>()

        var i = 0
        if (tokens.isNotEmpty() && tokens[0].equals("curl", ignoreCase = true)) {
            i = 1
        }
        while (i < tokens.size) {
            val token = tokens[i]
            when {
                token == "-X" || token == "--request" -> {
                    method = tokens.getOrNull(i + 1)?.uppercase()
                    i += 2
                }
                token.startsWith("--request=") -> {
                    method = token.removePrefix("--request=").uppercase()
                    i++
                }
                token == "-H" || token == "--header" -> {
                    tokens.getOrNull(i + 1)?.let { parseHeader(it)?.let(headers::add) }
                    i += 2
                }
                token.startsWith("--header=") -> {
                    parseHeader(token.removePrefix("--header="))?.let(headers::add)
                    i++
                }
                token == "-d" || token == "--data" || token == "--data-raw" ||
                    token == "--data-binary" || token == "--data-ascii" -> {
                    tokens.getOrNull(i + 1)?.let(bodyParts::add)
                    i += 2
                }
                DATA_PREFIXES.any { token.startsWith(it) } -> {
                    val prefix = DATA_PREFIXES.first { token.startsWith(it) }
                    bodyParts.add(token.removePrefix(prefix))
                    i++
                }
                token == "--url" -> {
                    url = url ?: tokens.getOrNull(i + 1)
                    i += 2
                }
                token.startsWith("--url=") -> {
                    url = url ?: token.removePrefix("--url=")
                    i++
                }
                token in NO_ARG_FLAGS -> i++
                token in ARG_FLAGS_TO_SKIP -> i += 2
                token.startsWith("-") && token.length > 1 -> i++
                else -> {
                    if (url == null) {
                        url = token
                    }
                    i++
                }
            }
        }

        val resolvedUrl = url?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("The request address was not found in the curl command (URL)")
        val body = if (bodyParts.isEmpty()) null else bodyParts.joinToString(separator = "&")
        val resolvedMethod = method?.takeIf { it.isNotBlank() }
            ?: if (body != null) "POST" else "GET"
        return ParsedCurl(
            url = resolvedUrl,
            method = resolvedMethod,
            headers = headers,
            body = body
        )
    }

    private val DATA_PREFIXES = listOf(
        "--data-raw=",
        "--data-binary=",
        "--data-ascii=",
        "--data="
    )

    private val NO_ARG_FLAGS = setOf(
        "-s", "--silent",
        "-v", "--verbose",
        "-L", "--location",
        "-k", "--insecure",
        "--compressed",
        "-f", "--fail",
        "-#", "--progress-bar",
        "-g", "--globoff",
        "-i", "--include"
    )

    // Options that need to be skipped along with the following parameters (we don't need their values).
    private val ARG_FLAGS_TO_SKIP = setOf(
        "-o", "--output",
        "-A", "--user-agent",
        "-e", "--referer",
        "-u", "--user",
        "-m", "--max-time",
        "--connect-timeout",
        "--retry"
    )

    private fun parseHeader(raw: String): Pair<String, String>? {
        val idx = raw.indexOf(':')
        if (idx <= 0) {
            return null
        }
        val name = raw.substring(0, idx).trim()
        val value = raw.substring(idx + 1).trim()
        return if (name.isEmpty()) null else name to value
    }

    /**
     * Shell participles: support single quotes (as is), double quotes (handling `\" \\ \`\$` escape), backslash continuation and
     * The backslash outside the quotation mark escapes.
     */
    private fun tokenize(input: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()
        var hasToken = false
        var i = 0
        val n = input.length
        while (i < n) {
            val c = input[i]
            when (c) {
                ' ', '\t', '\r', '\n' -> {
                    if (hasToken) {
                        tokens.add(current.toString())
                        current.setLength(0)
                        hasToken = false
                    }
                    i++
                }
                '\\' -> {
                    val next = input.getOrNull(i + 1)
                    when (next) {
                        null -> i++
                        '\n' -> i += 2
                        '\r' -> {
                            i += 2
                            if (input.getOrNull(i) == '\n') i++
                        }
                        else -> {
                            current.append(next)
                            hasToken = true
                            i += 2
                        }
                    }
                }
                '\'' -> {
                    hasToken = true
                    i++
                    while (i < n && input[i] != '\'') {
                        current.append(input[i])
                        i++
                    }
                    if (i < n) i++
                }
                '"' -> {
                    hasToken = true
                    i++
                    while (i < n && input[i] != '"') {
                        val ch = input[i]
                        if (ch == '\\' && i + 1 < n) {
                            val next = input[i + 1]
                            if (next == '"' || next == '\\' || next == '`' || next == '$') {
                                current.append(next)
                                i += 2
                            } else if (next == '\n') {
                                i += 2
                            } else {
                                current.append(ch)
                                i++
                            }
                        } else {
                            current.append(ch)
                            i++
                        }
                    }
                    if (i < n) i++
                }
                else -> {
                    current.append(c)
                    hasToken = true
                    i++
                }
            }
        }
        if (hasToken) {
            tokens.add(current.toString())
        }
        return tokens
    }

    private fun jsonEscape(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                else -> if (ch < ' ') {
                    sb.append("\\u").append("%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }
}
