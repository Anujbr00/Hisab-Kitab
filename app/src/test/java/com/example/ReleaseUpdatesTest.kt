package com.example

import com.example.data.ReleaseUpdates
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReleaseUpdatesTest {

    private fun asset(name: String): JSONObject =
        JSONObject()
            .put("name", name)
            .put(
                "browser_download_url",
                "https://github.com/Anujbr00/Hisab-Kitab/releases/download/v1.1.2/$name"
            )

    private fun releaseJson(
        tag: String,
        vararg assetNames: String,
        prerelease: Boolean = false
    ): JSONObject {
        val assets = JSONArray()
        assetNames.forEach { assets.put(asset(it)) }
        return JSONObject()
            .put("tag_name", tag)
            .put("draft", false)
            .put("prerelease", prerelease)
            .put("assets", assets)
    }

    // Asset names actually uploaded today by .github/workflows/build-apk.yml
    private val v112Assets = arrayOf(
        "HisabKitab-1.1.2-arm64-v8a.apk",
        "HisabKitab-1.1.2-armeabi-v7a.apk",
        "HisabKitab-1.1.2-universal.apk",
        "HisabKitab-1.1.2-x86.apk",
        "HisabKitab-1.1.2-x86_64.apk",
        "SHA256SUMS.txt"
    )

    @Test
    fun versionCodeFor_parsesStableTags() {
        assertEquals(1_001_002, ReleaseUpdates.versionCodeFor("v1.1.2"))
        assertEquals(1_001_002, ReleaseUpdates.versionCodeFor("1.1.2"))
        assertEquals(1_000_000, ReleaseUpdates.versionCodeFor("v1.0.0"))
    }

    @Test
    fun versionCodeFor_rejectsNonStableTags() {
        assertNull(ReleaseUpdates.versionCodeFor("v0.1.4-beta"))
        assertNull(ReleaseUpdates.versionCodeFor("v1.1"))
        assertNull(ReleaseUpdates.versionCodeFor("nightly"))
        assertNull(ReleaseUpdates.versionCodeFor(""))
    }

    @Test
    fun selectDownload_prefersDeviceAbiFromCurrentReleaseAssets() {
        val assets = releaseJson("v1.1.2", *v112Assets).getJSONArray("assets")
        val url = ReleaseUpdates.selectDownload(assets, listOf("arm64-v8a", "armeabi-v7a"))
        assertEquals(
            "https://github.com/Anujbr00/Hisab-Kitab/releases/download/v1.1.2/HisabKitab-1.1.2-arm64-v8a.apk",
            url
        )
    }

    @Test
    fun selectDownload_fallsBackToUniversalAndLegacyNames() {
        // No APK for this device's ABI (arm64-v8a) published: use universal.
        val noDeviceAbi = JSONArray()
            .put(asset("HisabKitab-1.1.2-x86.apk"))
            .put(asset("HisabKitab-1.1.2-universal.apk"))
        assertTrue(
            ReleaseUpdates.selectDownload(noDeviceAbi, listOf("arm64-v8a"))!!
                .endsWith("HisabKitab-1.1.2-universal.apk")
        )

        // Older releases used a plain HisabKitab-<tag>.apk name.
        val legacy = JSONArray().put(asset("HisabKitab-v1.0.1.apk"))
        assertTrue(
            ReleaseUpdates.selectDownload(legacy, listOf("arm64-v8a"))!!.endsWith("HisabKitab-v1.0.1.apk")
        )
    }

    @Test
    fun selectDownload_neverOffersWrongAbiOrNonApk() {
        val wrongAbiOnly = JSONArray()
            .put(asset("HisabKitab-1.1.2-x86_64.apk"))
            .put(asset("SHA256SUMS.txt"))
            .put(asset("HisabKitab-1.1.2-arm64-v8a-debug.apk"))
        assertNull(ReleaseUpdates.selectDownload(wrongAbiOnly, listOf("arm64-v8a")))
    }

    @Test
    fun releaseFromJson_detectsUpdateNewerThanInstalled() {
        val release = ReleaseUpdates.releaseFromJson(
            releaseJson("v1.1.2", *v112Assets),
            currentVersionCode = 1_001_000, // v1.1.0
            supportedAbis = listOf("arm64-v8a")
        )
        assertEquals("v1.1.2", release?.tag)
        assertTrue(release!!.download.endsWith("HisabKitab-1.1.2-arm64-v8a.apk"))
    }

    @Test
    fun releaseFromJson_ignoresInstalledPrereleaseAndAssetless() {
        // Already on v1.1.2
        assertNull(
            ReleaseUpdates.releaseFromJson(
                releaseJson("v1.1.2", *v112Assets), 1_001_002, listOf("arm64-v8a")
            )
        )
        // Prerelease newer than installed
        assertNull(
            ReleaseUpdates.releaseFromJson(
                releaseJson("v0.1.4-beta", "HisabKitab-v0.1.4-beta-debug.apk", prerelease = true),
                0, listOf("arm64-v8a")
            )
        )
        // v1.1.1 was published with no assets at all
        assertNull(
            ReleaseUpdates.releaseFromJson(releaseJson("v1.1.1"), 1_001_000, listOf("arm64-v8a"))
        )
    }

    @Test
    fun bestRelease_skipsAssetlessLatestAndFindsDownloadableUpdate() {
        // Reproduces the reported bug: /releases/latest was v1.1.1 (no APKs),
        // and v1.1.2's APK names did not match the old hard-coded filename.
        val body = JSONArray()
            .put(releaseJson("v1.1.1"))
            .put(releaseJson("v1.1.2", *v112Assets))
            .put(releaseJson("v0.1.4-beta", "HisabKitab-v0.1.4-beta-debug.apk", prerelease = true))
            .toString()

        val release = ReleaseUpdates.bestRelease(
            body,
            currentVersionCode = 1_001_000,
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a")
        )

        assertEquals("v1.1.2", release?.tag)
        assertTrue(release!!.download.endsWith("HisabKitab-1.1.2-arm64-v8a.apk"))
    }

    @Test
    fun bestRelease_returnsNullWhenUpToDate() {
        val body = JSONArray()
            .put(releaseJson("v1.1.2", *v112Assets))
            .toString()
        assertNull(
            ReleaseUpdates.bestRelease(body, 1_001_002, listOf("arm64-v8a"))
        )
    }
}
