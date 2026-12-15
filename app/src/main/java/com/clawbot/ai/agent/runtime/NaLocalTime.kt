package com.clawbot.ai.agent.runtime

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Pure calendar conversion. No connection, Agent session, or state changes. */
internal object NaLocalTime {
    fun convert(args: Map<String, Any?>): Map<String, String> {
        val zone = ZoneId.of(args["timezone"]?.toString()?.trim().orEmpty())
        val local = args["localTime"]?.toString()?.trim()
        val at = args["at"]?.toString()?.trim()
        require((local.isNullOrEmpty()) != (at.isNullOrEmpty())) { "Please select a time conversion method." }
        val formatter = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")
        if (!at.isNullOrEmpty()) {
            return mapOf("localTime" to formatter.format(Instant.parse(at).atZone(zone)), "timezone" to zone.id)
        }
        require(Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}").matches(local!!)) { "Please select the full date and time." }
        val wall = LocalDateTime.parse(local, formatter.withResolverStyle(java.time.format.ResolverStyle.STRICT))
        val offsets = zone.rules.getValidOffsets(wall)
        require(offsets.isNotEmpty()) { "This time zone does not have this time due to daylight saving time, please select another time." }
        require(offsets.size == 1) { "This time occurs twice due to daylight saving time, please fill in the advanced settings with a clear offset of the ISO time." }
        return mapOf("at" to wall.toInstant(offsets.single()).toString(), "timezone" to zone.id)
    }
}
