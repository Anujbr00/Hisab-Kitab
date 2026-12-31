package com.example.data

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object ReleaseUpdates {
    private const val repo = "Anujbr00/Hisab-Kitab"
    private const val autoCheckIntervalMs = 86_400_000L
    internal val client = OkHttpClient.Builder()
        .followSslRedirects(false)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val mutex = Mutex()

    data class Release(val tag: String, val download: String, val size: Long = 0, val digest: String = "")

    // ABIs published by the release workflow (see splits in app/build.gradle.kts).
    private val knownAbis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    suspend fun check(context: Context, manual: Boolean): Release? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("release_updates", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (!manual && now - prefs.getLong("last_check", 0L) in 0 until autoCheckIntervalMs) {
                return@withContext null
            }
            // List releases instead of /releases/latest: a latest release published
            // without any APK assets (e.g. v1.1.1) must not hide an older, downloadable
            // release that is still newer than the installed version.
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repo/releases?per_page=30")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "HisabKitab-Android")
                .build()
            client.newCall(request).execute().use { response ->
                // A 404 here means the repo is private, renamed or deleted, so
                // installed apps cannot see any releases. Surface that as an
                // error instead of silently reporting "up to date".
                check(response.isSuccessful) { "Release check failed (${response.code})" }
                // Only throttle after a successful response, so a transient network
                // failure does not suppress automatic checks for a whole day.
                prefs.edit().putLong("last_check", now).apply()
                val body = response.body?.string().orEmpty()
                bestRelease(body, BuildConfig.VERSION_CODE, Build.SUPPORTED_ABIS.toList())
            }
        }
    }

    /**
     * Version code for a release tag, using the same formula as `versionCode` in
     * app/build.gradle.kts (major * 1_000_000 + minor * 1_000 + patch).
     * Returns null for tags that are not a plain `vX.Y.Z` (e.g. beta tags).
     */
    internal fun versionCodeFor(tag: String): Int? {
        val match = Regex("[vV]?([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})").matchEntire(tag.trim())
            ?: return null
        val (major, minor, patch) = match.destructured
        return major.toInt() * 1_000_000 + minor.toInt() * 1_000 + patch.toInt()
    }

    /**
     * Picks the APK to download from a release's assets.
     *
     * The release workflow uploads per-ABI APKs named
     * `HisabKitab-<version>-<abi>.apk` plus a `-universal.apk`, while older
     * releases used a plain `HisabKitab-<tag>.apk`. Match either naming scheme:
     * prefer the APK built for this device's ABI, fall back to universal /
     * ABI-less APKs, and never offer an APK built for a different ABI.
     */
    internal fun selectDownload(assets: JSONArray, supportedAbis: List<String>): String? {
        var bestAbiUrl: String? = null
        var bestAbiIndex = Int.MAX_VALUE
        var fallbackUrl: String? = null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val url = asset.optString("browser_download_url")
            val name = asset.optString("name").lowercase()
            if (url.isBlank() || !name.endsWith(".apk") || name.contains("debug")) continue
            val abi = knownAbis.firstOrNull { name.endsWith("-$it.apk") }
            if (abi == null) {
                // Universal APK or legacy ABI-less name: usable on any device.
                if (fallbackUrl == null) fallbackUrl = url
            } else {
                val abiIndex = supportedAbis.indexOf(abi)
                if (abiIndex >= 0 && abiIndex < bestAbiIndex) {
                    bestAbiIndex = abiIndex
                    bestAbiUrl = url
                }
            }
        }
        return bestAbiUrl ?: fallbackUrl
    }

    internal fun releaseFromJson(
        json: JSONObject,
        currentVersionCode: Int,
        supportedAbis: List<String>
    ): Release? {
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null
        val tag = json.optString("tag_name").trim()
        val code = versionCodeFor(tag) ?: return null
        if (code <= currentVersionCode) return null
        val assets = json.optJSONArray("assets") ?: return null
        val download = selectDownload(assets, supportedAbis) ?: return null
        val asset = (0 until assets.length()).asSequence().mapNotNull { assets.optJSONObject(it) }
            .first { it.optString("browser_download_url") == download }
        return Release(tag, download, asset.optLong("size"), asset.optString("digest"))
    }

    /** Newest (highest version) stable release that is newer than [currentVersionCode] and has a usable APK. */
    internal fun bestRelease(
        body: String,
        currentVersionCode: Int,
        supportedAbis: List<String>
    ): Release? {
        val releases = JSONArray(body)
        var best: Release? = null
        var bestCode = currentVersionCode
        for (i in 0 until releases.length()) {
            val json = releases.optJSONObject(i) ?: continue
            val release = releaseFromJson(json, currentVersionCode, supportedAbis) ?: continue
            val code = versionCodeFor(release.tag) ?: continue
            if (code > bestCode) {
                best = release
                bestCode = code
            }
        }
        return best
    }
}
