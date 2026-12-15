package com.clawbot.ai.plugin.official

import com.clawbot.ai.plugin.ClawBotPluginToolDefinition
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The small, user-facing toolbox exposed by the ClawBotLink runtime bundle. */
object ClawBotLinkAgentTools {
    const val DEVICES = "clawbot_link_devices"
    const val CONTROL = "clawbot_link_control"
    const val EVENTS = "clawbot_link_events"

    val TOOL_NAMES = linkedSetOf(
        DEVICES,
        CONTROL,
        EVENTS,
    )

    fun definitions(): List<ClawBotPluginToolDefinition> = listOf(
        definition(
            name = DEVICES,
            displayName = "View Collaboration Devices",
            description = "Lists the devices in the current ClawBotLink connection, the status of the connection, the online accessibility, and readiness. readiness.device can be used to query the power, charging, network, interaction and locking status; returns only a summary of safe equipment.",
        ),
        definition(
            name = CONTROL,
            displayName = "Control of collaborative equipment",
            description = "Perform a typed ClawBotLink action on a clear device. Connections, states, messages, and future abilities are expressed through action and input, without adding new tools to the scenario.",
            required = listOf("device_id", "action"),
            properties = mapOf(
                "device_id" to stringProperty("Stable device from clawbot_link_devices ID."),
                "action" to stringProperty("typed action, such as connect, status, or send_message."),
                "input" to objectProperty("Structured input of action; it is omitted when there is no input."),
            ),
        ),
        definition(
            name = EVENTS,
            displayName = "Read or subscribe to collaboration events",
            description = "Read or subscribe to Agent-safe events from a clear device; mode=read does a read, mode=subscribe opens the reflow, mode=stop stops the reflow. Cursor supports disconnected recovery.",
            required = listOf("device_id"),
            properties = mapOf(
                "device_id" to stringProperty("Stable device from clawbot_link_devices ID."),
                "event_types" to arrayProperty(
                    description = "The type of ClawBotLink event to read, such as AGENT_MESSAGE_RECEIVED, NOTIFICATION_UPSERTED, NOTIFICATION_REMOVED. You can only use the Agent-safe type.",
                ),
                "wait_ms" to integerProperty("The maximum number of milliseconds is waited, ranging from 0 to 30,000."),
                "cursor" to stringProperty("The previous return of the opaque cursor; do not modify yourself."),
                "mode" to enumProperty(
                    description = "read once read; subscribe to open continuous reflow; stop the return.",
                    values = listOf("read", "subscribe", "stop"),
                ),
            ),
        ),
    )

    private fun definition(
        name: String,
        displayName: String,
        description: String,
        required: List<String> = emptyList(),
        properties: Map<String, kotlinx.serialization.json.JsonObject> = emptyMap(),
    ) = ClawBotPluginToolDefinition(
        name = name,
        displayName = displayName,
        description = description,
        parameters = buildJsonObject {
            put("type", "object")
            if (required.isNotEmpty()) {
                put("required", buildJsonArray {
                    required.forEach { add(JsonPrimitive(it)) }
                })
            }
            put("properties", buildJsonObject {
                properties.forEach { (key, value) -> put(key, value) }
            })
            put("additionalProperties", false)
        },
    )

    private fun stringProperty(description: String) = buildJsonObject {
        put("type", "string")
        put("description", description)
    }

    private fun objectProperty(description: String) = buildJsonObject {
        put("type", "object")
        put("description", description)
    }

    private fun integerProperty(description: String) = buildJsonObject {
        put("type", "integer")
        put("description", description)
    }

    private fun arrayProperty(description: String) = buildJsonObject {
        put("type", "array")
        put("description", description)
        put("items", buildJsonObject {
            put("type", "string")
        })
        put("minItems", 1)
        put("maxItems", 8)
    }

    private fun enumProperty(description: String, values: List<String>) = buildJsonObject {
        put("type", "string")
        put("description", description)
        put("enum", buildJsonArray { values.forEach { add(JsonPrimitive(it)) } })
    }
}
