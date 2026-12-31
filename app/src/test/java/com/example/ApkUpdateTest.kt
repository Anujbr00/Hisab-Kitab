package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.data.ApkUpdate
import com.example.data.ReleaseUpdates
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApkUpdateTest {
    private val url = "https://github.com/Anujbr00/Hisab-Kitab/releases/download/V1.1.5/HisabKitab-1.1.5-universal.apk"
    private val digest = "sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
    private val release = ReleaseUpdates.Release("V1.1.5", url, 3, digest)

    @Test fun selectsSizeAndDigestOfDeviceAsset() {
        fun asset(name: String, size: Long) = JSONObject()
            .put("browser_download_url", url.substringBeforeLast('/') + "/" + name)
            .put("name", name).put("size", size).put("digest", digest)
        val assets = JSONArray().put(asset("Other-x86.apk", 123)).put(asset(url.substringAfterLast('/'), 3))
        val json = JSONObject().put("tag_name", release.tag).put("assets", assets)
        assertEquals(release, ReleaseUpdates.releaseFromJson(json, 1, listOf("arm64-v8a")))
    }

    @Test fun rejectsUnexpectedSourcesAndIncompleteMetadata() {
        assertTrue(ApkUpdate.trusted(release))
        assertFalse(ApkUpdate.trusted(release.copy(download = url.replace("github.com", "example.com"))))
        assertFalse(ApkUpdate.trusted(release.copy(download = url.replace("V1.1.5", "V1.1.4"))))
        assertFalse(ApkUpdate.trusted(release.copy(download = url.replace("https:", "http:"))))
        assertFalse(ApkUpdate.trusted(release.copy(size = Long.MAX_VALUE)))
        assertFalse(ApkUpdate.trusted(release.copy(digest = "")))
    }

    @Test fun rejectsCorruptionTruncationAndExtraBytes() {
        val file = File.createTempFile("update", ".apk")
        try {
            for (bad in listOf("abd", "ab", "abcd")) {
                assertThrows(IllegalArgumentException::class.java) {
                    ApkUpdate.copyVerified(bad.byteInputStream(), file, release) {}
                }
            }
            var percent = 0
            ApkUpdate.copyVerified("abc".byteInputStream(), file, release) { percent = it }
            assertEquals(100, percent)
            assertEquals("abc", file.readText())
        } finally { file.delete() }
    }

    @Test fun installerGetsReadOnlyContentUri() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val folder = File(app.cacheDir, "updates").apply { mkdirs() }
        val file = File.createTempFile("hisab-", ".apk", folder)
        try {
            val intent = ApkUpdate.installIntent(app, file)
            assertEquals("content", intent.data?.scheme)
            assertEquals(app.packageName + ".fileprovider", intent.data?.authority)
            assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, intent.flags)
        } finally { file.delete() }
    }
}
