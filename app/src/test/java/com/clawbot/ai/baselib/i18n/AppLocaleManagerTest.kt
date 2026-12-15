package com.clawbot.ai.baselib.i18n

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLocaleManagerTest {
    @Test
    fun resolvePromptLocaleUsesCanonicalEnglishForEveryStoredMode() {
        assertEquals(
            PromptLocale.EN_US,
            AppLocaleManager.resolvePromptLocale(AppLanguageMode.EN, Locale.SIMPLIFIED_CHINESE)
        )
        assertEquals(
            PromptLocale.EN_US,
            AppLocaleManager.resolvePromptLocale(AppLanguageMode.ZH_HANS, Locale.US)
        )
        assertEquals(
            PromptLocale.EN_US,
            AppLocaleManager.resolvePromptLocale(AppLanguageMode.SYSTEM, Locale.US)
        )
        assertEquals(
            PromptLocale.EN_US,
            AppLocaleManager.resolvePromptLocale(AppLanguageMode.SYSTEM, Locale.SIMPLIFIED_CHINESE)
        )
        assertEquals(
            PromptLocale.EN_US,
            AppLocaleManager.resolvePromptLocale(AppLanguageMode.AR, Locale.SIMPLIFIED_CHINESE)
        )
        assertEquals(
            PromptLocale.EN_US,
            AppLocaleManager.resolvePromptLocale(AppLanguageMode.SYSTEM, Locale.forLanguageTag("ar"))
        )
    }
}
