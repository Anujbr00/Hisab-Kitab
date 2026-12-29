package com.example.ui.sheets

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.KhatabookImportParser
import com.example.data.KhatabookImportPreview
import com.example.data.KhatabookMessage
import com.example.ui.theme.HisabTheme
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

/** Kept by R8 ProGuard rule so @JavascriptInterface survives release minification. */
class KhatabookJsBridge(private val onJson: (String) -> Unit) {
    @JavascriptInterface
    fun onMessage(json: String) {
        onJson(json)
    }
}

private sealed interface KhatabookStep {
    data object Browser : KhatabookStep
    data class Importing(val book: String?) : KhatabookStep
    data class Preview(val data: KhatabookImportPreview) : KhatabookStep
    data class Error(val message: String) : KhatabookStep
}

private fun formatPaiseInr(paise: Long): String {
    val nf = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val rupees = abs(paise) / 100.0
    if (abs(paise) % 100L == 0L) {
        nf.maximumFractionDigits = 0
        nf.minimumFractionDigits = 0
    } else {
        nf.maximumFractionDigits = 2
        nf.minimumFractionDigits = 2
    }
    return nf.format(rupees)
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun KhatabookImportSheet(
    onDismiss: () -> Unit,
    onConfirmImport: (KhatabookImportPreview, onFinished: () -> Unit) -> Unit,
    onNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val colors = HisabTheme.colors
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var step by remember { mutableStateOf<KhatabookStep>(KhatabookStep.Browser) }
    var pageLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    val blockedMessage = stringResource(R.string.kb_blocked_url)

    val importScript = remember(context) {
        runCatching {
            context.assets.open("khatabook-import.js").bufferedReader().use { it.readText() }
        }.getOrDefault("")
    }

    val webViewRef = remember { mutableStateOf<WebView?>(null) }

    val handleMessage: (String) -> Unit = remember {
        { rawJson ->
            val parsed = KhatabookImportParser.parseMessage(rawJson)
            mainHandler.post {
                when (parsed) {
                    is KhatabookMessage.Progress -> step = KhatabookStep.Importing(parsed.book)
                    is KhatabookMessage.Done -> {
                        if (parsed.preview.people.isEmpty() && parsed.preview.debts.isEmpty()) {
                            step = KhatabookStep.Error(context.getString(R.string.kb_empty_preview))
                        } else {
                            step = KhatabookStep.Preview(parsed.preview)
                        }
                    }
                    is KhatabookMessage.Error -> step = KhatabookStep.Error(parsed.message)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            webViewRef.value?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.removeJavascriptInterface("LenaDena")
                    wv.loadUrl("about:blank")
                    wv.clearHistory()
                    wv.clearCache(true)
                    wv.destroy()
                }
            }
            webViewRef.value = null
            runCatching {
                val cm = CookieManager.getInstance()
                cm.removeAllCookies(null)
                cm.flush()
            }
            runCatching {
                WebStorage.getInstance().deleteAllData()
            }
        }
    }

    BackHandler(enabled = !isSaving) {
        if (step is KhatabookStep.Preview || step is KhatabookStep.Error) {
            step = KhatabookStep.Browser
        } else {
            onDismiss()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            // Header: close X top-left (48.dp touch target), centered title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = { if (!isSaving) onDismiss() },
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .testTag("kb_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.kb_close),
                        tint = colors.text,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.kb_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 56.dp)
                )
            }
            HorizontalDivider(color = colors.border, thickness = 1.dp)

            when (val current = step) {
                is KhatabookStep.Browser -> {
                    Text(
                        text = stringResource(R.string.kb_instruction),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.card)
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                    if (pageLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.text,
                            trackColor = colors.card2
                        )
                    }
                    AndroidView(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("kb_webview"),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.userAgentString = KhatabookImportParser.DESKTOP_USER_AGENT
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.setSupportZoom(true)
                                settings.builtInZoomControls = true
                                settings.displayZoomControls = false
                                settings.allowFileAccess = false
                                settings.allowContentAccess = false
                                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                settings.setSupportMultipleWindows(false)
                                addJavascriptInterface(KhatabookJsBridge(handleMessage), "LenaDena")
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val url = request?.url?.toString()
                                        return if (KhatabookImportParser.isAllowedUrl(url)) {
                                            false
                                        } else {
                                            if (request?.isForMainFrame == true) {
                                                onNotice(blockedMessage)
                                            }
                                            true
                                        }
                                    }

                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: android.graphics.Bitmap?
                                    ) {
                                        if (!KhatabookImportParser.isAllowedUrl(url)) {
                                            view?.stopLoading()
                                            return
                                        }
                                        pageLoading = true
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        pageLoading = false
                                    }
                                }
                                webViewRef.value = this
                                loadUrl(KhatabookImportParser.ENTRY_URL)
                            }
                        }
                    )
                    Surface(color = colors.bg, tonalElevation = 0.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Button(
                                onClick = {
                                    val wv = webViewRef.value
                                    if (wv == null || importScript.isBlank()) {
                                        step = KhatabookStep.Error("Import script could not be loaded.")
                                        return@Button
                                    }
                                    if (!KhatabookImportParser.isAllowedUrl(wv.url)) {
                                        onNotice(blockedMessage)
                                        return@Button
                                    }
                                    step = KhatabookStep.Importing(null)
                                    wv.evaluateJavascript(importScript, null)
                                },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primaryButtonBg,
                                    contentColor = colors.primaryButtonFg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("kb_import_now_btn")
                            ) {
                                Text(
                                    text = stringResource(R.string.kb_import_now),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                    }
                }

                is KhatabookStep.Importing -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(color = colors.text)
                            Text(
                                text = if (current.book.isNullOrBlank()) {
                                    stringResource(R.string.kb_preparing)
                                } else {
                                    stringResource(R.string.kb_importing_book, current.book)
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.text,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                is KhatabookStep.Error -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 420.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = colors.red,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = stringResource(R.string.kb_error_title),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text
                            )
                            Text(
                                text = current.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { step = KhatabookStep.Browser },
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primaryButtonBg,
                                    contentColor = colors.primaryButtonFg
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("kb_retry_btn")
                            ) {
                                Text(text = stringResource(R.string.kb_try_again))
                            }
                        }
                    }
                }

                is KhatabookStep.Preview -> {
                    val data = current.data
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.kb_preview_title),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.text
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.kb_preview_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textMuted
                            )
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = colors.card,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StatBox(
                                            label = stringResource(R.string.kb_stat_people),
                                            value = data.people.size.toString(),
                                            valueColor = colors.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatBox(
                                            label = stringResource(R.string.kb_stat_entries),
                                            value = data.debts.size.toString(),
                                            valueColor = colors.text,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                                    // Balances, not turnover: these two are the numbers Khatabook's
                                    // home screen shows, so the user can verify the import.
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StatBox(
                                            label = stringResource(R.string.kb_stat_get),
                                            value = formatPaiseInr(data.netGetPaise),
                                            valueColor = colors.green,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatBox(
                                            label = stringResource(R.string.kb_stat_give),
                                            value = formatPaiseInr(data.netGivePaise),
                                            valueColor = colors.red,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.kb_net_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                                    Text(
                                        text = stringResource(
                                            R.string.kb_lifetime_fmt,
                                            formatPaiseInr(data.totalGivePaise),
                                            formatPaiseInr(data.totalGetPaise)
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                    Text(
                                        text = context.resources.getQuantityString(
                                            R.plurals.kb_books_count, data.booksCount, data.booksCount
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textMuted
                                    )
                                    if (data.skippedZero > 0 || data.orphans > 0) {
                                        Text(
                                            text = stringResource(R.string.kb_skipped_fmt, data.skippedZero, data.orphans),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Text(
                                text = stringResource(R.string.kb_reimport_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        items(data.personSummaries.take(20), key = { it.personId }) { person ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.card,
                                border = BorderStroke(1.dp, colors.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text(
                                            text = person.name,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = colors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = context.resources.getQuantityString(
                                                R.plurals.kb_entries_count, person.entryCount, person.entryCount
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textMuted
                                        )
                                    }
                                    val amtColor = when {
                                        person.netPaise > 0L -> colors.green
                                        person.netPaise < 0L -> colors.red
                                        else -> colors.textMuted
                                    }
                                    Text(
                                        text = formatPaiseInr(person.netPaise),
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = amtColor,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        if (data.personSummaries.size > 20) {
                            item {
                                Text(
                                    text = stringResource(R.string.kb_more_people_fmt, data.personSummaries.size - 20),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp)
                                )
                            }
                        }
                        item { Spacer(modifier = Modifier.height(8.dp)) }
                    }

                    HorizontalDivider(color = colors.border, thickness = 1.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { step = KhatabookStep.Browser },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, colors.border),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("kb_back_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.kb_back),
                                color = colors.text
                            )
                        }
                        Button(
                            onClick = {
                                if (isSaving) return@Button
                                isSaving = true
                                onConfirmImport(data) {
                                    isSaving = false
                                    onDismiss()
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primaryButtonBg,
                                contentColor = colors.primaryButtonFg
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("kb_confirm_import_btn")
                        ) {
                            Text(
                                text = stringResource(
                                    if (isSaving) R.string.kb_saving else R.string.kb_confirm_import
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = HisabTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = valueColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
