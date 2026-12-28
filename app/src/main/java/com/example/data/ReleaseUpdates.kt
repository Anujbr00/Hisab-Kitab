package com.example.data

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

object ReleaseUpdates {
    private const val repo = "Anujbr00/Hisab-Kitab"
    private val client = OkHttpClient()
    private val mutex = Mutex()
    data class Release(val tag: String, val download: String)

    suspend fun check(context: Context, manual: Boolean): Release? = mutex.withLock {
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences("release_updates", Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (!manual && now - prefs.getLong("last_check", 0L) in 0 until 86_400_000L) return@withContext null
            prefs.edit().putLong("last_check", now).apply()
            val request = Request.Builder().url("https://api.github.com/repos/$repo/releases/latest").build()
            client.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext null
                check(response.isSuccessful) { "Release check failed" }
                val json = JSONObject(requireNotNull(response.body).string())
                val tag = json.getString("tag_name")
                val match = Regex("v([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})").matchEntire(tag) ?: return@withContext null
                val (major, minor, patch) = match.destructured
                val code = major.toInt() * 1_000_000 + minor.toInt() * 1000 + patch.toInt()
                if (code <= BuildConfig.VERSION_CODE) return@withContext null
                val expected = "https://github.com/$repo/releases/download/$tag/HisabKitab-$tag.apk"
                val assets = json.getJSONArray("assets")
                if ((0 until assets.length()).none { assets.getJSONObject(it).optString("browser_download_url") == expected }) return@withContext null
                Release(tag, expected)
            }
        }
    }
}
