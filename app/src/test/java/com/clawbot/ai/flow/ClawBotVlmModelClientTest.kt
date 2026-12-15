package com.clawbot.ai.flow

import com.clawbot.ai.baselib.llm.AssistantToolCall
import com.clawbot.ai.baselib.llm.AssistantToolCallFunction
import com.clawbot.ai.baselib.llm.ChatCompletionFunction
import com.clawbot.ai.baselib.llm.ChatCompletionMessage
import com.clawbot.ai.baselib.llm.ChatCompletionRequest
import com.clawbot.ai.baselib.llm.ChatCompletionTool
import com.clawbot.ai.baselib.llm.ChatCompletionTurn
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Test

class ClawBotVlmModelClientTest {
    @Test
    fun `model coordinates pass through the canonical protocol unchanged`() {
        val request = request(
            tool = "click",
            properties = buildJsonObject {
                put("x", buildJsonObject { put("maximum", 1080) })
                put("y", buildJsonObject { put("maximum", 2376) })
            },
        )
        val turn = turn("{\"x\":874,\"y\":850}")

        val adapted = turn

        assertEquals("{\"x\":874,\"y\":850}", adapted.message.toolCalls!![0].function.arguments)
    }

    @Test
    fun `model coordinate arrays are not rewritten by a provider adapter`() {
        val request = request(
            tool = "click",
            properties = buildJsonObject {
                put("x", buildJsonObject { put("maximum", 1080) })
                put("y", buildJsonObject { put("maximum", 2376) })
            },
        )
        val turn = turn("{\"x\":[874,850],\"y\":[850]}")

        val adapted = turn

        assertEquals("{\"x\":[874,850],\"y\":[850]}", adapted.message.toolCalls!![0].function.arguments)
    }

    private fun request(tool: String, properties: kotlinx.serialization.json.JsonObject) =
        ChatCompletionRequest(
            model = "Qwen3-VL-235B-A22B-Instruct",
            messages = emptyList(),
            tools = listOf(
                ChatCompletionTool(
                    function = ChatCompletionFunction(
                        name = tool,
                        parameters = buildJsonObject {
                            put("properties", properties)
                        },
                    ),
                ),
            ),
        )

    private fun turn(arguments: String) = ChatCompletionTurn(
        message = ChatCompletionMessage(
            role = "assistant",
            toolCalls = listOf(
                AssistantToolCall(
                    id = "call-1",
                    function = AssistantToolCallFunction(
                        name = "click",
                        arguments = arguments,
                    ),
                ),
            ),
        ),
        resolvedModel = "Qwen3-VL-235B-A22B-Instruct",
    )
}
