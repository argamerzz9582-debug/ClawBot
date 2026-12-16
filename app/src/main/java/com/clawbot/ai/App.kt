package com.clawbot.ai

import BaseApplication
import android.os.SystemClock
import com.clawbot.ai.baselib.account.AccountCredentialStorageException
import com.clawbot.ai.baselib.account.ClawBotAccount
import com.clawbot.ai.baselib.database.DatabaseHelper
import com.clawbot.ai.baselib.i18n.AppLocaleManager
import com.clawbot.ai.baselib.llm.ModelProviderConfigStore
import com.clawbot.ai.baselib.llm.PlatformAiProvisioner
import com.clawbot.ai.baselib.util.AppSecretStore
import com.clawbot.ai.baselib.util.CredentialEndpointSecurity
import com.clawbot.ai.baselib.util.ClawBotLog
import com.clawbot.ai.agent.AgentPromptSettingsStore
import com.clawbot.ai.agent.AgentConversationHistoryRepository
import com.clawbot.ai.agent.AgentRuntimeFeatureFlags
import com.clawbot.ai.agent.AgentWorkspaceManager
import com.clawbot.ai.agent.SkillIndexService
import com.clawbot.ai.agent.WorkspaceMemoryRollupScheduler
import com.clawbot.ai.agent.WorkspaceScheduledTaskScheduler
import com.clawbot.ai.activity.StartupThemeResolver
import com.clawbot.ai.activity.RetainedPlatformChannel
import com.clawbot.ai.cleanup.LegacyLocalModelDataCleanup
import com.clawbot.ai.cleanup.RetiredAgentInstallationCleanup
import com.clawbot.ai.mcp.McpServerManager
import com.clawbot.ai.plugin.ClawBotPluginHost
import com.clawbot.ai.plugin.official.OfficialClawBotPluginProviders
import com.clawbot.ai.quicklog.QuickLogWidgetUpdater
import com.clawbot.ai.update.AppUpdateManager
import com.clawbot.ai.util.NestedBackgroundStateUtil
import com.clawbot.ai.vlm.DebugClawBotProviderBootstrap
import com.clawbot.ai.baselib.privileged.PrivilegedCapabilityManager
import com.rk.resources.Res
import com.tencent.mmkv.MMKV
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.embedding.engine.FlutterEngineGroup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class App : BaseApplication() {
    companion object {
        lateinit var instance: App

        private var flutterEngineGroup: FlutterEngineGroup? = null
        private var cachedMainEngine: FlutterEngine? = null
        private var cachedMainPlatformChannel: RetainedPlatformChannel? = null

        fun getFlutterEngineGroup(): FlutterEngineGroup {
            if (flutterEngineGroup == null) {
                flutterEngineGroup = FlutterEngineGroup(instance)
                ClawBotLog.d("AppStartup", "FlutterEngineGroup created")
            }
            return flutterEngineGroup!!
        }

        fun getCachedMainEngine(): FlutterEngine {
            if (cachedMainEngine == null) {
                val engineStart = SystemClock.elapsedRealtime()
                ClawBotLog.d("AppStartup", "Creating main engine from FlutterEngineGroup")

                cachedMainEngine = getFlutterEngineGroup().createAndRunDefaultEngine(instance)
                cachedMainPlatformChannel = RetainedPlatformChannel(
                    cachedMainEngine!!.dartExecutor
                )

                ClawBotLog.d(
                    "AppStartup",
                    "Main engine created, cost: ${SystemClock.elapsedRealtime() - engineStart}ms"
                )
            }
            return cachedMainEngine!!
        }

        fun getMainPlatformChannel(): RetainedPlatformChannel {
            getCachedMainEngine()
            return checkNotNull(cachedMainPlatformChannel)
        }

    }

    @OptIn(DelicateCoroutinesApi::class)
    override fun onCreate() {
        val appStartTime = SystemClock.elapsedRealtime()
        ClawBotLog.d("AppStartup", "App onCreate start")
        super.onCreate()
        ClawBotLog.d(
            "AppStartup",
            "App super.onCreate cost: ${SystemClock.elapsedRealtime() - appStartTime}ms"
        )
        instance = this
        measureStartupStep("Startup theme and locale") {
            StartupThemeResolver.applyStoredApplicationNightMode(this)
            AppLocaleManager.applyAppLocale(this)
        }
        com.rk.libcommons.application = this
        Res.application = this

        measureStartupStep("File inbox index") {
            com.clawbot.ai.mcp.McpFileInbox.initialize(this)
        }
        measureStartupStep("Credentials and providers") {
            MMKV.initialize(this)
            CredentialEndpointSecurity.configureDebugLoopback(BuildConfig.DEBUG)
            AppSecretStore.prepare(this)
            ModelProviderConfigStore.initialize(this)
            com.clawbot.ai.baselib.llm.chatgpt.ChatGptOAuthManager.initialize(this)
            DebugClawBotProviderBootstrap.install(this)
            OfficialClawBotPluginProviders.register()
            ClawBotAccount.initialize(
                context = this,
                baseUrl = BuildConfig.BASE_URL,
                platformGatewayUrl = BuildConfig.AI_GATEWAY_URL,
                allowInsecureLoopback = BuildConfig.DEBUG,
                cloudServiceAccessProvider = {
                    AppUpdateManager.getCloudServiceAccessState(this)
                },
            )
        }
        AgentPromptSettingsStore.initializeAndCleanupLegacyFiles(this)
        LegacyLocalModelDataCleanup.start(this)
        RetiredAgentInstallationCleanup.start(this)
        setupUncaughtExceptionHandler()

        DatabaseHelper.init(this)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                AgentConversationHistoryRepository(this@App).purgeLegacyStreamEvents()
            }.onSuccess { deleted ->
                if (deleted > 0) {
                    ClawBotLog.i(
                        "AppStartup",
                        "Removed $deleted legacy ACP stream events from history",
                    )
                }
            }.onFailure { error ->
                ClawBotLog.w(
                    "AppStartup",
                    "Legacy ACP stream-event cleanup failed: ${error.message}",
                )
            }
        }

        NestedBackgroundStateUtil.init(this)
        com.clawbot.ai.notifications.NaMessageService.initialize(this)
        com.clawbot.ai.baselib.llm.ModelSceneRegistry.init(this)
        measureStartupStep("Workspace and built-in skills") {
            runCatching {
                val workspaceManager = AgentWorkspaceManager(this)
                // Seeding resolves skillsRoot() before reading the registry, which
                // already initializes the workspace. Avoid a duplicate asset scan.
                SkillIndexService(this, workspaceManager).seedBuiltinSkillsIfNeeded()
            }.onFailure { error ->
                ClawBotLog.w("AppStartup", "Workspace preparation failed", error)
            }
        }
        // Seed built-in skills before restoring enabled runtime-bundle plugins.
        // Both paths materialize files under the same skills directory; starting
        // plugin recovery first can race the seeder and leave the plugin disabled.
        if (AgentRuntimeFeatureFlags.ENABLE_PLUGIN_RUNTIME) {
            initializeOfficialPlugins()
        }
        runCatching {
            WorkspaceMemoryRollupScheduler(this).ensureScheduledIfEnabled()
        }
        runCatching {
            WorkspaceScheduledTaskScheduler(this).rescheduleAllEnabled()
        }
        runCatching {
            QuickLogWidgetUpdater.updateAll(this)
        }
        runCatching {
            PrivilegedCapabilityManager.get(this).initialize()
        }

        initSDKsAfterPrivacyConsent()
        // Restore the persisted local MCP service after the application process
        // is recreated.  The server still binds on its IO scope, so startup is
        // not blocked, while the settings channel can synchronously finish the
        // same restore if the first state query wins the race.
        if (AgentRuntimeFeatureFlags.ENABLE_LOCAL_MCP_SERVER) {
            McpServerManager.restoreIfEnabled(this)
        } else {
            // Stop a previously persisted server so the clean baseline has no
            // local MCP listener or background MCP work at all.
            McpServerManager.stopServer()
        }
        // MainActivity starts the shared environment installer after Flutter's
        // first frame. Background-only process starts do not trigger setup.
        ClawBotLog.d(
            "AppStartup",
            "App onCreate total cost: ${SystemClock.elapsedRealtime() - appStartTime}ms"
        )
    }

    private inline fun <T> measureStartupStep(name: String, operation: () -> T): T {
        val start = SystemClock.elapsedRealtime()
        try {
            return operation()
        } finally {
            ClawBotLog.i("AppStartup", "$name cost: ${SystemClock.elapsedRealtime() - start}ms")
        }
    }

    private fun setupUncaughtExceptionHandler() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                ClawBotLog.storeCrashLog(
                    tag = "UncaughtException",
                    message = "Thread: ${thread.name}",
                    throwable = throwable,
                )
            } catch (_: Throwable) {
                // Preserve the original crash path even if crash-log persistence fails.
            } finally {
                if (defaultHandler != null) {
                    defaultHandler.uncaughtException(thread, throwable)
                } else {
                    android.os.Process.killProcess(android.os.Process.myPid())
                    kotlin.system.exitProcess(10)
                }
            }
        }
    }

    private fun initializeOfficialPlugins() {
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                ClawBotPluginHost.get(this@App).list()
            }.onFailure { error ->
                ClawBotLog.w(
                    "AppStartup",
                    "Official plugin initialization failed: ${error.message}",
                )
            }
        }
    }

    fun initSDKsAfterPrivacyConsent() {
        ClawBotLog.d("AppStartup", "initSDKsAfterPrivacyConsent start")
        AppUpdateManager.schedulePeriodicChecks(this)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                AppUpdateManager.checkNow(this@App, force = true)
            }.onFailure {
                ClawBotLog.w("AppStartup", "Cloud-service version policy check failed: ${it.message}")
            }
            val signedIn = runCatching {
                ClawBotAccount.isConfigured() && ClawBotAccount.repository().isSignedIn()
            }.onFailure { error ->
                if (error is AccountCredentialStorageException) {
                    ClawBotLog.w(
                        "AppStartup",
                        "Secure account storage is temporarily unavailable; deferring AI sync",
                    )
                } else {
                    ClawBotLog.w("AppStartup", "Account session state check failed: ${error.message}")
                }
            }.getOrDefault(false)
            if (signedIn && ClawBotAccount.currentCloudServiceAccess().allowed) {
                runCatching {
                    val settings = ClawBotAccount.repository().getAiSettings()
                    PlatformAiProvisioner.synchronize(settings)
                }
            }
        }
        ClawBotLog.d("AppStartup", "initSDKsAfterPrivacyConsent completed")
    }
}
