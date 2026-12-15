package com.clawbot.ai.baselib.i18n

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

enum class AppLanguageMode(val storageValue: String) {
    SYSTEM("system"),
    ZH_HANS("zhHans"),
    EN("en"),
    PT_BR("ptBr"),
    AR("ar");

    companion object {
        fun fromStorageValue(raw: String?): AppLanguageMode {
            val normalized = raw?.trim()
            if (normalized in setOf("zhHans", "zh", "zh-CN")) return EN
            return entries.firstOrNull { it.storageValue == normalized } ?: SYSTEM
        }
    }
}

enum class PromptLocale(
    val tag: String,
    val locale: Locale
) {
    ZH_CN("zh-CN", Locale.SIMPLIFIED_CHINESE),
    EN_US("en-US", Locale.US);

    companion object {
        fun fromTag(raw: String?): PromptLocale? {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when (normalized) {
                "zh", "zh-cn", "zh_hans", "zh-hans" -> EN_US
                "en", "en-us" -> EN_US
                else -> null
            }
        }
    }
}

data class LocalizedText(
    val zhCN: String,
    val enUS: String
) {
    @Suppress("UNUSED_PARAMETER")
    fun resolve(locale: PromptLocale): String = enUS

    fun resolve(context: Context): String = resolve(AppLocaleManager.resolvePromptLocale(context))
}

object AppLocaleManager {
    private const val FLUTTER_PREFS_NAME = "FlutterSharedPreferences"
    private const val FLUTTER_LANGUAGE_KEY = "flutter.language_option"

    fun readStoredLanguageMode(context: Context): AppLanguageMode {
        val prefs = context.applicationContext.getSharedPreferences(
            FLUTTER_PREFS_NAME,
            Context.MODE_PRIVATE
        )
        return AppLanguageMode.fromStorageValue(prefs.getString(FLUTTER_LANGUAGE_KEY, null))
    }

    fun resolvePromptLocale(context: Context): PromptLocale {
        return resolvePromptLocale(
            mode = readStoredLanguageMode(context),
            systemLocale = systemLocale(context)
        )
    }

    @Suppress("UNUSED_PARAMETER")
    fun resolvePromptLocale(
        mode: AppLanguageMode,
        systemLocale: Locale
    ): PromptLocale = PromptLocale.EN_US

    fun resolveUiLocale(context: Context): Locale {
        val mode = readStoredLanguageMode(context)
        val sysLocale = systemLocale(context)
        return when (mode) {
            AppLanguageMode.ZH_HANS -> Locale.US
            AppLanguageMode.EN -> Locale.US
            AppLanguageMode.PT_BR -> Locale.forLanguageTag("pt-BR")
            AppLanguageMode.AR -> Locale.forLanguageTag("ar")
            AppLanguageMode.SYSTEM -> when (sysLocale.language.lowercase()) {
                "zh" -> Locale.US
                "pt" -> Locale.forLanguageTag("pt-BR")
                "ar" -> Locale.forLanguageTag("ar")
                else -> Locale.US
            }
        }
    }

    fun currentPromptLocale(): PromptLocale {
        return normalize(Locale.getDefault())
    }

    fun currentLocale(context: Context): Locale {
        return resolvePromptLocale(context).locale
    }

    fun currentLocale(): Locale {
        return currentPromptLocale().locale
    }

    fun isEnglish(context: Context): Boolean {
        return resolvePromptLocale(context) == PromptLocale.EN_US
    }

    fun isEnglish(): Boolean {
        return currentPromptLocale() == PromptLocale.EN_US
    }

    fun brandName(context: Context): String {
        return brandName(resolvePromptLocale(context))
    }

    fun brandName(): String {
        return brandName(currentPromptLocale())
    }

    @Suppress("UNUSED_PARAMETER")
    fun brandName(locale: PromptLocale): String = "ClawBot"

    fun applyAppLocale(context: Context): Locale {
        val locale = resolveUiLocale(context)
        Locale.setDefault(locale)
        val resources = context.applicationContext.resources
        val configuration = Configuration(resources.configuration)
        configuration.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val locales = if (locale.language.lowercase() in setOf("pt", "ar")) {
                LocaleList(locale, Locale.US)
            } else {
                LocaleList(locale)
            }
            configuration.setLocales(locales)
        }
        @Suppress("DEPRECATION")
        resources.updateConfiguration(configuration, resources.displayMetrics)
        return locale
    }

    fun localizedContext(context: Context): Context {
        val locale = resolveUiLocale(context)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val locales = if (locale.language.lowercase() in setOf("pt", "ar")) {
                LocaleList(locale, Locale.US)
            } else {
                LocaleList(locale)
            }
            configuration.setLocales(locales)
        }
        return context.createConfigurationContext(configuration)
    }

    private fun systemLocale(context: Context): Locale {
        val configuration = context.applicationContext.resources.configuration
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            configuration.locales.takeIf { !it.isEmpty }?.get(0) ?: Locale.getDefault()
        } else {
            @Suppress("DEPRECATION")
            configuration.locale ?: Locale.getDefault()
        }
    }

    private fun normalize(@Suppress("UNUSED_PARAMETER") locale: Locale): PromptLocale = PromptLocale.EN_US
}
