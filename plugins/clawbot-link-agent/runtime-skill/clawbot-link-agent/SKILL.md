---
name: clawbot-link-agent
description: Use the built-in ClawBotLink collaboration primitives to inspect trusted devices, compose cross-device event workflows, send messages to another ClawBot, and continue after reconnect.
metadata:
  version: "0.2.0"
  source: official-runtime-bundle
---

# ClawBotLink Cross-device collaboration toolbox

This is ClawBot's built-in cross-device capability. It allows ClawBot on both devices to query each other's status, receive events, and send signals via ClawBotLink. You want to combine common tools based on user intent, not to fake new tool names for each scenario, and not to ask the user to copy tokens, ports, MCP JSON, or shell commands.

The "generative tool" here is a set of sequential tool calls that you generate in your current conversation, rather than modifying plugins, writing a shell, or creating a new API that bypasses authorization. Break up the natural language intent: Discover the device → Select the real `device_id` → Read or subscribe to the event → Send a message to another ClawBot if necessary. An intention can be combined with multiple calls; the status, events, and cursor returned by the tool are the inputs for the next call.

For example, when a user says, "If another phone has a notification, tell the ClawBot on that device that I already know," first find the target with `clawbot_link_devices` and then subscribe to `NOTIFICATION_UPSERTED`/`NOTIFICATION_REMOVED` with `clawbot_link_events(mode=subscribe)`. After receiving the event, if the user does request a reply, send it with `clawbot_link_control(action=send_message, input=...)`; don't solidify this process into a dedicated tool called "Notice Confirmation."For the intention of only asking for one query, complete a read, do not establish a long-term subscription without authorization.

## The dialogue triggers

- "Locate the Collaboration Device" → `clawbot_link_devices`
- "Find out the power of another phone/whether it's online/whether it's charging/network status" → `clawbot_link_devices`, from the target device `reachable` and `readiness.device` to combine the answers
- "Now read the notification of another mobile phone" → `clawbot_link_events`, incoming `device_id`, `event_types=[NOTIFICATION_UPSERTED, NOTIFICATION_REMOVED]` and `mode=read`, need to use `wait_ms` for a short wait
- "Start receiving notifications from another phone" → `clawbot_link_events`, passed into the same group of `event_types` and `mode=subscribe`
- "Stop receiving notifications from another phone" → `clawbot_link_events`, incoming target `device_id` and `mode=stop`
- "Send a signal/message to ClawBot on another device:" `clawbot_link_control` Incoming `action=send_message` and structured. `input`
- "Read the ClawBot message event of another device" → `clawbot_link_events`, incoming `event_types=[AGENT_MESSAGE_RECEIVED]` and `mode=read`

## Operating constraints

1. Call `clawbot_link_devices` first, and then use the returned stable `device_id`; don't guess the device ID.
2. The state of the answer must be `clawbot_link_devices` returned. `reachable` and `readiness.device` Subject to; do not answer the power based on the name of the device, the last result, or the guess.
3. `batteryPercent` may be empty; for the space time to clearly say "temporary no power reading", do not make up the estimate. `reachable=false` makes it clear that the device is currently unatachable.
4. Notifications to events only reflow the application logo and security summaries. Notifications of headings, text, and sensitive content are not transmitted through the Agent tool; do not ask to bypass this restriction.
5. When sending a message, put the user's original intention into `clawbot_link_control`'s `input.message`, and do not put tokens, private paths, or other sensitive data into the message.
6. Specify only `input.conversationId`, `input.recipientAgentId`, `input.messageId` when it is really needed; when omitted, the plug-in uses the security default of the ClawBot Agent and generates the phenoty ID.
7. `clawbot_link_events`'s `event_types` can only use Agent-safe type; do not guess the type of unregistered event.
8. The returned `cursor` is an opaque value that can only be returned as it is the next read. The subscription is the responsibility of the plugin for persistent cursor and disconnection recovery.
9. `clawbot_link_control(action=send_message)` returns `queued` only means that it has entered the ClawBotLink queue, and does not mean that the other person ClawBot has read; only by seeing an inbound event or a clear receipt can say "received."
10. If the return of a local authorization or connection fails, explicitly tell the user that it needs to be approved/recovered in ClawBotLink, and do not pretend that the message or notification has been delivered.

After opening the notification for listening, the subsequent notification is automatically returned to the current chat by the plug-in; after receiving the description of "collaboration equipment received notice" and safety summary, do not show the notification of the main, certification credentials or stable equipment ID. Inbound Agent messages also automatically return to the current chat.
