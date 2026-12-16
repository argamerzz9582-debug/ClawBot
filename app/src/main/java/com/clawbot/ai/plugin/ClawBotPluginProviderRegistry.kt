package com.clawbot.ai.plugin

import android.content.Context
import java.util.concurrent.CopyOnWriteArrayList

object ClawBotPluginProviderRegistry {
    private data class Registration(
        val id: String,
        val factory: (Context) -> ClawBotPluginProvider
    )

    private val registrations = CopyOnWriteArrayList<Registration>()
    private val sources = CopyOnWriteArrayList<RegistrationSource>()

    private data class RegistrationSource(
        val id: String,
        val factory: (Context) -> List<ClawBotPluginProvider>
    )

    fun register(id: String, factory: (Context) -> ClawBotPluginProvider) {
        require(id.isNotBlank()) { "Plugin provider registration id cannot be blank" }
        require(registrations.none { it.id == id }) {
            "Plugin provider is already registered: $id"
        }
        registrations += Registration(id = id, factory = factory)
    }

    fun registerSource(
        id: String,
        factory: (Context) -> List<ClawBotPluginProvider>
    ) {
        require(id.isNotBlank()) { "Plugin provider source id cannot be blank" }
        require(sources.none { it.id == id }) {
            "Plugin provider source is already registered: $id"
        }
        sources += RegistrationSource(id = id, factory = factory)
    }

    internal fun createProviders(context: Context): List<ClawBotPluginProvider> {
        return registrations.map { registration -> registration.factory(context) } +
            sources.flatMap { source -> source.factory(context) }
    }
}
