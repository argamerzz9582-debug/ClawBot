package com.clawbot.ai.agent

import com.clawbot.ai.baselib.llm.contentText as sharedContentText

typealias ChatCompletionRequest = com.clawbot.ai.baselib.llm.ChatCompletionRequest
typealias ChatCompletionStreamOptions = com.clawbot.ai.baselib.llm.ChatCompletionStreamOptions
typealias ChatCompletionMessage = com.clawbot.ai.baselib.llm.ChatCompletionMessage
typealias ChatCompletionTool = com.clawbot.ai.baselib.llm.ChatCompletionTool
typealias ChatCompletionFunction = com.clawbot.ai.baselib.llm.ChatCompletionFunction
typealias AssistantToolCall = com.clawbot.ai.baselib.llm.AssistantToolCall
typealias AssistantToolCallFunction = com.clawbot.ai.baselib.llm.AssistantToolCallFunction
typealias ChatCompletionResponse = com.clawbot.ai.baselib.llm.ChatCompletionResponse
typealias ChatCompletionChoice = com.clawbot.ai.baselib.llm.ChatCompletionChoice
typealias ChatCompletionAssistantMessage = com.clawbot.ai.baselib.llm.ChatCompletionAssistantMessage
typealias ChatCompletionStreamChunk = com.clawbot.ai.baselib.llm.ChatCompletionStreamChunk
typealias ChatCompletionStreamChoice = com.clawbot.ai.baselib.llm.ChatCompletionStreamChoice
typealias ChatCompletionDelta = com.clawbot.ai.baselib.llm.ChatCompletionDelta
typealias ChatCompletionLegacyFunctionCall = com.clawbot.ai.baselib.llm.ChatCompletionLegacyFunctionCall
typealias ChatCompletionToolCallDelta = com.clawbot.ai.baselib.llm.ChatCompletionToolCallDelta
typealias ChatCompletionToolCallFunctionDelta = com.clawbot.ai.baselib.llm.ChatCompletionToolCallFunctionDelta
typealias ChatCompletionUsage = com.clawbot.ai.baselib.llm.ChatCompletionUsage
typealias ChatCompletionTurn = com.clawbot.ai.baselib.llm.ChatCompletionTurn

fun ChatCompletionMessage.contentText(): String = this.sharedContentText()
