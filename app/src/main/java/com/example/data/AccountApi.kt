package com.example.data

import com.example.BuildConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject

internal class AccountError(val status: Int, message: String) : IOException(message)

internal object AccountApi : AccountClient(BuildConfig.HISABKITAB_API_URL)

internal open class AccountClient(private val baseUrl: String) {
    private val client = OkHttpClient.Builder().followRedirects(false).build()

    suspend fun request(
        path: String,
        body: JSONObject? = null,
        token: String? = null,
        method: String = if (body == null) "GET" else "POST"
    ): JSONObject = withContext(Dispatchers.IO) {
        val rawBase = baseUrl.trim().trimEnd('/')
        if (rawBase.isEmpty() || rawBase == "unconfigured") {
            throw AccountError(0, "Cloud sync is not configured in this build.")
        }
        val apiBase = if (rawBase.endsWith("/api/v1")) rawBase else "$rawBase/api/v1"
        val builder = Request.Builder().url("$apiBase/$path")
        if (token != null) builder.header("Authorization", "Bearer $token")
        builder.method(method, body?.toString()?.toRequestBody("application/json".toMediaType()))
        client.newCall(builder.build()).execute().use { response ->
            val result = try {
                JSONObject(response.body?.string().orEmpty())
            } catch (_: JSONException) {
                throw AccountError(response.code, "The account service returned an unexpected response.")
            }
            if (!response.isSuccessful || !result.optBoolean("ok")) {
                throw AccountError(response.code, result.optJSONObject("error")?.optString("message")
                    ?: "The account service could not complete the request.")
            }
            result.optJSONObject("data") ?: throw IOException("Missing account details")
        }
    }
}
