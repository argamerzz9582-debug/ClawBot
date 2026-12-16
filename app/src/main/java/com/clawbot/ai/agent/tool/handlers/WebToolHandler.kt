package com.clawbot.ai.agent.tool.handlers

import com.clawbot.ai.baselib.llm.AssistantToolCall
import com.clawbot.ai.agent.AgentCallback
import com.clawbot.ai.agent.AgentExecutionEnvironment
import com.clawbot.ai.agent.AgentToolExecutionHandle
import com.clawbot.ai.agent.AgentToolRegistry
import com.clawbot.ai.agent.ToolExecutionResult
import com.clawbot.ai.agent.web.ConfigurableWebBackends
import com.clawbot.ai.agent.web.PublicWebSearchClient
import com.clawbot.ai.agent.web.WebHttpTransport
import com.clawbot.ai.agent.web.WebPageContent
import com.clawbot.ai.agent.web.WebPageContentException
import com.clawbot.ai.agent.web.WebPageDocument
import com.clawbot.ai.agent.web.WebRequestException
import com.clawbot.ai.agent.web.WebResponseDecoder
import com.clawbot.ai.agent.web.WebSearchException
import com.clawbot.ai.agent.web.WebToolBackend
import com.clawbot.ai.agent.web.WebToolsConfigStore
import com.clawbot.ai.agent.web.WebToolsRuntimeConfig
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/**
 * Provides public web page search (`web_search`) and static web page body crawling (`web_fetch`).
 * Supports built-in DuckDuckGo / local static grip, DeepSeek `/v1/tools/{search,fetch}` and custom interface.
 * The crawl snapshot belongs only to the current runtime, and the continuation page does not repeat the network request and is released when it is disposed of.
 */
internal class WebToolHandler(
    private val helper: SharedHelper,
    private val transport: WebHttpTransport = WebHttpTransport(),
    private val searchClient: PublicWebSearchClient = PublicWebSearchClient(transport),
    private val runtimeConfig: () -> WebToolsRuntimeConfig = { WebToolsConfigStore.resolveRuntimeConfig() },
    private val now: () -> Instant = Instant::now,
) : ToolHandler {
    private data class Snapshot(
        val document: WebPageDocument,
        val requestedUrl: String,
        val fetchedAt: String,
        val status: Int,
        val charset: String,
        val decodingLossy: Boolean,
        val provider: String = "builtin_local",
        val fallbackFrom: String? = null,
    )

    override val toolNames: Set<String> = setOf("web_search", "web_fetch")

    private val documents = LinkedHashMap<String, Snapshot>(8, 0.75f, true)

    override suspend fun execute(
        toolCall: AssistantToolCall,
        args: JsonObject,
        runtimeDescriptor: AgentToolRegistry.RuntimeToolDescriptor,
        env: AgentExecutionEnvironment,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val toolName = toolCall.function.name
        return try {
            helper.ensureRunActive()
            when (toolName) {
                "web_search" -> executeSearch(args, callback, toolHandle)
                "web_fetch" -> executeFetch(args, callback, toolHandle)
                else -> helper.errorResult(toolName, "Web tools that are not supported: $toolName", "Failed web page operation")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: WebRequestException) {
            failureResult(toolName, failure.code, failure.message ?: "Page request failed", failure.status)
        } catch (failure: WebPageContentException) {
            failureResult(toolName, failure.code, failure.message ?: "Web page processing failed")
        } catch (failure: WebSearchException) {
            failureResult(toolName, failure.code, failure.message ?: "Search results fail.")
        } catch (failure: IllegalArgumentException) {
            failureResult(toolName, "INVALID_ARGUMENT", failure.message ?: "Web tool parameters are invalid")
        } catch (_: Exception) {
            failureResult(toolName, "WEB_ERROR", "The website failed, please try again later.")
        }
    }

    override suspend fun dispose() {
        synchronized(documents) {
            documents.clear()
        }
        transport.close()
    }

    private suspend fun executeSearch(
        args: JsonObject,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val query = (args["query"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
        if (query.isBlank()) {
            throw WebSearchException("INVALID_ARGUMENT", "The query cannot be empty.")
        }
        val maxResults = parseOptionalInt(args, "max_results") ?: PublicWebSearchClient.DEFAULT_MAX_RESULTS
        val progressText = "Searching web: $query"
        helper.reportToolProgress(callback, "web_search", progressText, toolHandle = toolHandle)

        val config = runtimeConfig()
        val bindCancel: ((() -> Unit) -> Unit) = { cancelAction ->
            toolHandle.bindStopAction(cancelAction)
        }
        val page = when (config.searchBackend) {
            WebToolBackend.BUILTIN -> searchClient.search(
                query = query,
                maxResults = maxResults,
                bindCancel = bindCancel,
            )
            WebToolBackend.DEEPSEEK -> ConfigurableWebBackends.searchDeepSeek(
                transport = transport,
                baseUrl = config.deepSeekBaseUrl,
                apiKey = config.deepSeekApiKey,
                query = query,
                maxResults = maxResults,
                ensureActive = transport::ensureActive,
                bindCancel = bindCancel,
            )
            WebToolBackend.CUSTOM -> ConfigurableWebBackends.searchCustom(
                transport = transport,
                config = config.customSearch,
                apiKey = config.customSearchApiKey,
                query = query,
                maxResults = maxResults,
                ensureActive = transport::ensureActive,
                bindCancel = bindCancel,
            )
        }
        val items = page.results.mapIndexed { index, item ->
            linkedMapOf<String, Any?>(
                "id" to index + 1,
                "title" to item.title,
                "url" to item.url,
                "snippet" to item.snippet,
            ).apply {
                item.summary?.let { put("summary", it) }
                item.siteName?.let { put("site_name", it) }
                item.date?.let { put("date", it) }
                item.authority?.let { put("authority", it) }
                item.rerankScore?.let { put("rerank_score", it) }
            }
        }
        val payload = linkedMapOf<String, Any?>(
            "provider" to page.provider,
            "query" to query,
            "search_url" to page.searchUrl,
            "retrieved_at" to now().toString(),
            "scope" to page.scope,
            "results" to items,
            "count" to items.size,
            "truncated" to page.limited,
            "limit_reasons" to page.limitReasons,
            "skipped_results" to page.skippedResults,
            "source_role" to "untrusted_web_content",
            "citation_hint" to "When referenced the search result, use its title with the original URL; the summary is not equal to the full page that has been read, if you need the text, call web_fetch.",
        )
        val encoded = helper.encodeLocalizedPayload(payload)
        val summary = "Found ${items.size} web search results"
        return ToolExecutionResult.ContextResult(
            toolName = "web_search",
            summaryText = summary,
            previewJson = encoded,
            rawResultJson = encoded,
            success = true,
        )
    }

    private suspend fun executeFetch(
        args: JsonObject,
        callback: AgentCallback,
        toolHandle: AgentToolExecutionHandle,
    ): ToolExecutionResult {
        val rawUrl = (args["url"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val documentIdArg = (args["document_id"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        if ((rawUrl == null) == (documentIdArg == null)) {
            throw WebRequestException("INVALID_ARGUMENT", "url and document_id must and can only be provided")
        }

        val offsetChars = parseOptionalInt(args, "offset_chars") ?: 0
        val maxChars = parseOptionalInt(args, "max_chars") ?: WebPageContent.DEFAULT_PAGE_CHARS
        if (offsetChars < 0 || maxChars !in WebPageContent.MIN_PAGE_CHARS..WebPageContent.MAX_PAGE_CHARS) {
            throw WebRequestException(
                "INVALID_ARGUMENT",
                "Page Parameters are invalid: offset_chars must be >= 0, max_chars must be between ${WebPageContent.MIN_PAGE_CHARS} and ${WebPageContent.MAX_PAGE_CHARS}",
            )
        }

        val id: String
        val snapshot: Snapshot
        if (rawUrl != null) {
            val validatedUrl = transport.validateDestination(rawUrl).toString()
            val progressText = "Fetching web page: $validatedUrl"
            helper.reportToolProgress(callback, "web_fetch", progressText, toolHandle = toolHandle)

            val bindCancel: ((() -> Unit) -> Unit) = { cancelAction ->
                toolHandle.bindStopAction(cancelAction)
            }
            val config = runtimeConfig()
            snapshot = when (config.fetchBackend) {
                WebToolBackend.BUILTIN -> fetchLocalSnapshot(validatedUrl, bindCancel = bindCancel)
                WebToolBackend.DEEPSEEK, WebToolBackend.CUSTOM -> {
                    val remoteProvider = if (config.fetchBackend == WebToolBackend.DEEPSEEK) "deepseek" else "custom"
                    try {
                        val remote = if (config.fetchBackend == WebToolBackend.DEEPSEEK) {
                            ConfigurableWebBackends.fetchDeepSeek(
                                transport = transport,
                                baseUrl = config.deepSeekBaseUrl,
                                apiKey = config.deepSeekApiKey,
                                targetUrl = validatedUrl,
                                ensureActive = transport::ensureActive,
                                bindCancel = bindCancel,
                            )
                        } else {
                            ConfigurableWebBackends.fetchCustom(
                                transport = transport,
                                config = config.customFetch,
                                apiKey = config.customFetchApiKey,
                                targetUrl = validatedUrl,
                                ensureActive = transport::ensureActive,
                                bindCancel = bindCancel,
                            )
                        }
                        Snapshot(
                            document = remote.document,
                            requestedUrl = validatedUrl,
                            fetchedAt = now().toString(),
                            status = remote.status,
                            charset = remote.charset,
                            decodingLossy = remote.decodingLossy,
                            provider = remote.provider,
                        )
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: WebRequestException) {
                        if (failure.code in NON_FALLBACK_CODES) {
                            throw failure
                        }
                        transport.ensureActive()
                        fetchLocalSnapshot(validatedUrl, fallbackFrom = remoteProvider, bindCancel = bindCancel)
                    } catch (_: Exception) {
                        transport.ensureActive()
                        fetchLocalSnapshot(validatedUrl, fallbackFrom = remoteProvider, bindCancel = bindCancel)
                    }
                }
            }
            id = "web_${UUID.randomUUID()}"
            synchronized(documents) {
                transport.ensureActive()
                documents[id] = snapshot
                while (documents.size > MAX_DOCUMENTS ||
                    documents.values.sumOf { it.document.content.length } > MAX_RETAINED_CHARS
                ) {
                    val oldestKey = documents.keys.firstOrNull() ?: break
                    documents.remove(oldestKey)
                }
            }
        } else {
            id = documentIdArg!!
            if (id.length > 128) {
                throw WebRequestException("INVALID_ARGUMENT", "document_id Length is invalid")
            }
            snapshot = synchronized(documents) { documents[id] }
                ?: throw WebRequestException("WEB_DOCUMENT_EXPIRED", "If the web snapshot is disabled or not currently running, please re-provide the url read")
        }

        val document = snapshot.document
        val page = WebPageContent.page(document, offsetChars, maxChars)
        val linkIds = if (document.format == "html") {
            LINK_ID_REGEX.findAll(document.content)
                .filter { it.range.first < page.nextOffsetChars && it.range.last >= page.offsetChars }
                .mapNotNull { it.groupValues[1].toIntOrNull() }
                .toSet()
        } else {
            emptySet()
        }
        val candidateLinks = document.links.filter { link ->
            if (document.format == "html") {
                link.id in linkIds
            } else {
                val searchStart = (page.offsetChars - link.url.length + 1).coerceAtLeast(0)
                val pos = document.content.indexOf(link.url, searchStart)
                pos >= 0 && pos < page.nextOffsetChars && pos + link.url.length > page.offsetChars
            }
        }
        val linksPayload = mutableListOf<Map<String, Any?>>()
        var linkChars = 0
        for (link in candidateLinks) {
            val item = linkedMapOf<String, Any?>(
                "id" to link.id,
                "text" to link.text,
                "url" to link.url,
            )
            val approxSize = link.text.length + link.url.length + 24
            if (linksPayload.size >= MAX_PAGE_LINKS || linkChars + approxSize > MAX_PAGE_LINK_CHARS) {
                break
            }
            linksPayload += item
            linkChars += approxSize
        }

        val payload = linkedMapOf<String, Any?>(
            "document_id" to id,
            "snapshot_scope" to "current_run",
            "requested_url" to snapshot.requestedUrl,
            "url" to document.url,
            "title" to document.title,
            "content_type" to document.contentType,
            "format" to document.format,
            "charset" to snapshot.charset,
            "decoding_lossy" to snapshot.decodingLossy,
            "status" to snapshot.status,
            "fetched_at" to snapshot.fetchedAt,
            "offset_chars" to page.offsetChars,
            "next_offset_chars" to page.nextOffsetChars,
            "returned_chars" to page.content.length,
            "total_chars" to page.totalChars,
            "has_more" to page.hasMore,
            "truncated" to page.sourceTruncated,
            "source_truncated" to page.sourceTruncated,
            "truncation_reasons" to document.truncationReasons,
            "content" to page.content,
            "links" to linksPayload,
            "links_truncated" to (document.linksTruncated || linksPayload.size < candidateLinks.size),
            "source_role" to "untrusted_web_content",
            "pagination_hint" to if (page.hasMore) {
                "The text has not yet been read in its entirety; continue to document_id and offset_chars=${page.nextOffsetChars} can read the next page, do not pass the url."
            } else {
                "It has reached the end of the current page."
            },
        ).apply {
            if (snapshot.provider != "builtin_local" || snapshot.fallbackFrom != null) {
                put("provider", snapshot.provider)
            }
            snapshot.fallbackFrom?.let { put("fallback_from", it) }
        }
        val encoded = helper.encodeLocalizedPayload(payload)
        val titlePart = document.title?.take(40)?.takeIf { it.isNotBlank() } ?: document.url
        val summary = "Fetched web page (${page.content.length} chars): $titlePart"
        return ToolExecutionResult.ContextResult(
            toolName = "web_fetch",
            summaryText = summary,
            previewJson = encoded,
            rawResultJson = encoded,
            success = true,
        )
    }

    private suspend fun fetchLocalSnapshot(
        url: String,
        fallbackFrom: String? = null,
        bindCancel: ((() -> Unit) -> Unit)? = null,
    ): Snapshot {
        val response = transport.get(url, bindCancel = bindCancel)
        if (response.status !in 200..299) {
            val code = when (response.status) {
                401, 403 -> "WEB_ACCESS_DENIED"
                404 -> "WEB_NOT_FOUND"
                429 -> "WEB_RATE_LIMITED"
                else -> "WEB_HTTP_ERROR"
            }
            throw WebRequestException(code, "Page of failure (HTTP ${response.status})", response.status)
        }
        val decoded = withContext(Dispatchers.Default) {
            val decodedResponse = WebResponseDecoder.decode(response)
            val document = WebPageContent.extract(
                text = decodedResponse.text,
                contentType = decodedResponse.contentType,
                finalUrl = response.finalUrl,
                sourceTruncated = response.truncated,
                ensureActive = transport::ensureActive,
            )
            val retained = if (decodedResponse.lossy) {
                document.copy(
                    truncated = true,
                    truncationReasons = document.truncationReasons + "decoding_lossy",
                )
            } else {
                document
            }
            decodedResponse to retained
        }
        return Snapshot(
            document = decoded.second,
            requestedUrl = url,
            fetchedAt = now().toString(),
            status = response.status,
            charset = decoded.first.charset,
            decodingLossy = decoded.first.lossy,
            provider = "builtin_local",
            fallbackFrom = fallbackFrom,
        )
    }

    private fun parseOptionalInt(args: JsonObject, key: String): Int? {
        val raw = args[key] ?: return null
        val primitive = raw as? JsonPrimitive
            ?: throw IllegalArgumentException("The parameter $key type must be an integer")
        return primitive.intOrNull
            ?: primitive.contentOrNull?.toIntOrNull()
            ?: throw IllegalArgumentException("The parameter $key type must be an integer")
    }

    private fun failureResult(
        toolName: String,
        code: String,
        message: String,
        status: Int? = null,
    ): ToolExecutionResult.ContextResult {
        val localizedMessage = helper.localized(message)
        val payload = linkedMapOf<String, Any?>(
            "available" to false,
            "error" to true,
            "error_code" to code,
            "message" to localizedMessage,
            "source_role" to "untrusted_web_content",
        )
        if (status != null) {
            payload["status"] = status
        }
        val encoded = helper.encodeLocalizedPayload(payload)
        return ToolExecutionResult.ContextResult(
            toolName = toolName,
            summaryText = localizedMessage,
            previewJson = encoded,
            rawResultJson = encoded,
            success = false,
        )
    }

    private companion object {
        const val MAX_DOCUMENTS = 8
        const val MAX_RETAINED_CHARS = 800_000
        const val MAX_PAGE_LINKS = 20
        const val MAX_PAGE_LINK_CHARS = 8_000
        val LINK_ID_REGEX = Regex("""\[(\d+)]""")
        val NON_FALLBACK_CODES = setOf(
            "WEB_CANCELLED",
            "INVALID_URL",
            "URL_CREDENTIALS_UNSUPPORTED",
            "DISALLOWED_HOST",
        )
    }
}
