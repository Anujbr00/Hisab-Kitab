package com.example.data

import com.example.BuildConfig
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject

internal class AccountError(
    val status: Int,
    message: String,
    val code: String? = null
) : IOException(message)

internal object AccountApi : AccountClient(BuildConfig.HISABKITAB_API_URL)

internal open class AccountClient(private val baseUrl: String) {
    private val client by lazy { OkHttpClient.Builder().followRedirects(false).build() }
    private val sseClient by lazy {
        client.newBuilder()
            .readTimeout(0, java.util.concurrent.TimeUnit.MILLISECONDS)
            .build()
    }

    internal fun resolveUrl(path: String): String {
        val rawBase = baseUrl.trim().trim('"', '\'', ' ').trimEnd('/')
        if (rawBase.isEmpty() || rawBase == "unconfigured") {
            throw AccountError(0, "Cloud sync is not configured in this build.")
        }
        val withScheme = if (rawBase.startsWith("http://", ignoreCase = true) ||
            rawBase.startsWith("https://", ignoreCase = true)
        ) {
            rawBase
        } else {
            "https://$rawBase"
        }
        val apiBase = if (withScheme.endsWith("/api/v1")) withScheme else "$withScheme/api/v1"
        return "$apiBase/$path"
    }

    suspend fun streamEvents(
        token: String,
        onEvent: suspend (String) -> Unit,
        onConnectionState: (Boolean) -> Unit = {}
    ) = withContext(Dispatchers.IO) {
        try {
            val url = resolveUrl("cloud/events")
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $token")
                .header("Accept", "text/event-stream")
                .build()
            val call = sseClient.newCall(req)
            val watcher = launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                try { kotlinx.coroutines.awaitCancellation() } finally { call.cancel() }
            }
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw AccountError(response.code, "Event stream closed (${response.code}).")
                    }
                    onConnectionState(true)
                    val source = response.body?.source() ?: return@use
                    var eventName = ""
                    while (!source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        if (line.startsWith("event:")) {
                            eventName = line.removePrefix("event:").trim()
                        } else if (line.isEmpty() && eventName.isNotEmpty()) {
                            val ev = eventName
                            eventName = ""
                            onEvent(ev)
                        }
                    }
                }
            } finally {
                watcher.cancel()
            }
        } finally {
            // The fallback poll must resume as soon as the stream closes or reconnects fail.
            onConnectionState(false)
        }
    }

    internal fun resolveOrigin(): String {
        val rawBase = baseUrl.trim().trim('"', '\'', ' ').trimEnd('/')
        if (rawBase.isEmpty() || rawBase == "unconfigured") return ""
        val withScheme = if (rawBase.startsWith("http://", ignoreCase = true) ||
            rawBase.startsWith("https://", ignoreCase = true)
        ) rawBase else "https://$rawBase"
        val schemeEnd = withScheme.indexOf("://")
        if (schemeEnd == -1) return ""
        val pathStart = withScheme.indexOf('/', schemeEnd + 3)
        return if (pathStart == -1) withScheme else withScheme.substring(0, pathStart)
    }

    private fun parseEnvelope(response: okhttp3.Response): JSONObject {
        val result = try {
            JSONObject(response.body?.string().orEmpty())
        } catch (_: JSONException) {
            val reason = when (response.code) {
                404 -> " (not found)"
                502, 503, 504 -> " (server unavailable)"
                else -> ""
            }
            throw AccountError(
                response.code,
                "The account service returned HTTP ${response.code}$reason."
            )
        }
        if (!response.isSuccessful || !result.optBoolean("ok")) {
            val err = result.optJSONObject("error")
            val code = err?.optString("code")?.trim()?.ifBlank { null }
            val message = err?.optString("message")?.trim()?.ifBlank { null }
                ?: "The account service could not complete the request."
            throw AccountError(response.code, message, code)
        }
        return result.optJSONObject("data") ?: throw IOException("Missing account details")
    }

    open suspend fun uploadMultipart(
        path: String,
        fieldName: String,
        fileName: String,
        bytes: ByteArray,
        contentType: String = "image/jpeg",
        token: String? = null,
        method: String = "POST"
    ): JSONObject = withContext(Dispatchers.IO) {
        try {
            val url = resolveUrl(path)
            val multipart = okhttp3.MultipartBody.Builder()
                .setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart(
                    fieldName,
                    fileName,
                    bytes.toRequestBody(contentType.toMediaType())
                )
                .build()
            val builder = try {
                Request.Builder().url(url)
            } catch (_: IllegalArgumentException) {
                throw AccountError(0, "Invalid server URL configured.")
            }
            if (token != null) builder.header("Authorization", "Bearer $token")
            builder.method(method, multipart)
            client.newCall(builder.build()).execute().use { response ->
                parseEnvelope(response)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IOException) {
            throw e
        } catch (t: Throwable) {
            throw AccountError(0, "${t::class.java.simpleName}: ${t.message ?: "Upload failed"}")
        }
    }

    open suspend fun request(
        path: String,
        body: JSONObject? = null,
        token: String? = null,
        method: String = if (body == null) "GET" else "POST"
    ): JSONObject = withContext(Dispatchers.IO) {
        try {
            val url = resolveUrl(path)
            val builder = try {
                Request.Builder().url(url)
            } catch (_: IllegalArgumentException) {
                throw AccountError(0, "Invalid server URL configured.")
            }
            if (token != null) builder.header("Authorization", "Bearer $token")
            builder.method(method, body?.toString()?.toRequestBody("application/json".toMediaType()))
            client.newCall(builder.build()).execute().use { response ->
                parseEnvelope(response)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: IOException) {
            throw e
        } catch (t: Throwable) {
            throw AccountError(0, "${t::class.java.simpleName}: ${t.message ?: "Request failed"}")
        }
    }
}
