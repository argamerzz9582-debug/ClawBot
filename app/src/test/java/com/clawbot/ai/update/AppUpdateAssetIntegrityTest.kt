package com.clawbot.ai.update

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class AppUpdateAssetIntegrityTest {
    private fun workerPayload(withSha256Sibling: Boolean, withSize: Boolean = true): JSONObject {
        val sizePart = if (withSize) ",\"size\":41966981" else ""
        val apkEntry =
            "{\"name\":\"ClawBot-v9.9.9-standard.apk\"," +
                "\"browser_download_url\":\"https://example.com/a.apk\"" +
                sizePart +
                "}"
        val shaEntry =
            "{\"name\":\"ClawBot-v9.9.9-standard.apk.sha256\"," +
                "\"browser_download_url\":\"https://example.com/a.sha256\"," +
                "\"size\":64}"
        val assets = if (withSha256Sibling) "$apkEntry,$shaEntry" else apkEntry
        return JSONObject("{\"release\":{\"version\":\"9.9.9\",\"assets\":[$assets]}}")
    }

    @Test
    fun workerParseRetainsSha256SiblingAndAssetSize() {
        val state = AppUpdateManager.parseWorkerUpdateState(
            payload = workerPayload(withSha256Sibling = true),
            currentVersion = "1.0.0",
            includeBeta = false,
            downloadSource = ApkDownloadSource.GITHUB,
        )
        assertEquals("ClawBot-v9.9.9-standard.apk", state.apkName)
        assertEquals("ClawBot-v9.9.9-standard.apk.sha256", state.apkSha256AssetName)
        assertEquals(41966981L, state.apkSizeBytes)
        assertNull(state.apkSha256)
        assertTrue(state.hasUpdate)
    }

    @Test
    fun workerParseWithoutSha256SiblingLeavesAssetNameNull() {
        val state = AppUpdateManager.parseWorkerUpdateState(
            payload = workerPayload(withSha256Sibling = false, withSize = false),
            currentVersion = "1.0.0",
            includeBeta = false,
            downloadSource = ApkDownloadSource.GITHUB,
        )
        assertEquals("ClawBot-v9.9.9-standard.apk", state.apkName)
        assertNull(state.apkSha256AssetName)
        assertNull(state.apkSizeBytes)
    }

    @Test
    fun integrityFieldsSurviveMapRoundTrip() {
        val original = AppUpdateState(
            currentVersion = "1.0.0",
            latestVersion = "9.9.9",
            hasUpdate = true,
            checkedAt = 1L,
            publishedAt = 2L,
            releaseUrl = "https://example.com/r",
            releaseNotes = "",
            apkName = "a.apk",
            apkDownloadUrl = "https://example.com/a.apk",
            apkSha256 = "a".repeat(64),
            apkSha256AssetName = "a.apk.sha256",
            apkSizeBytes = 42L,
        )
        val map = original.toMap()
        assertEquals("a".repeat(64), map["apkSha256"])
        assertEquals("a.apk.sha256", map["apkSha256AssetName"])
        assertEquals(42L, map["apkSizeBytes"])

        val cleared = AppUpdateState(
            currentVersion = "1.0.0",
            latestVersion = "9.9.9",
            hasUpdate = true,
            checkedAt = 1L,
            publishedAt = 2L,
            releaseUrl = "",
            releaseNotes = "",
            apkName = "a.apk",
            apkDownloadUrl = "https://example.com/a.apk",
        ).let { state ->
            // Defaults: no integrity metadata carried over from nowhere.
            state.copy(apkSha256 = null, apkSha256AssetName = null, apkSizeBytes = null)
        }
        assertNull(cleared.apkSha256)
        assertNull(cleared.apkSha256AssetName)
        assertNull(cleared.apkSizeBytes)
    }

    @Test
    fun releaseAssetDefaultsKeepLegacyConstructorsWorking() {
        val legacy = ReleaseAsset(name = "a.apk", downloadUrl = "https://example.com/a.apk")
        assertNull(legacy.sha256)
        assertNull(legacy.sha256AssetName)
        assertNull(legacy.sizeBytes)
    }
}
