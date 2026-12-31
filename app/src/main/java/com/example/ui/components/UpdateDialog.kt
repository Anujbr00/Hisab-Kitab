package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.ApkUpdate
import com.example.data.ReleaseUpdates
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class UpdateViewModel : ViewModel() {
    var offer by mutableStateOf<ReleaseUpdates.Release?>(null)
        private set
    var progress by mutableIntStateOf(-1)
        private set
    var verified by mutableStateOf<File?>(null)
        private set
    var error by mutableIntStateOf(0)
    private var job: Job? = null

    fun show(release: ReleaseUpdates.Release) {
        if (offer == null) offer = release
    }

    fun start(context: android.content.Context) {
        val release = offer ?: return
        if (job?.isActive == true) return
        val app = context.applicationContext
        progress = 0
        error = 0
        job = viewModelScope.launch {
            try {
                verified = ApkUpdate.download(app, release) { progress = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IllegalArgumentException) {
                error = R.string.apk_unverified
            } catch (_: Exception) {
                error = R.string.apk_failed
            } finally {
                progress = -1
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        verified?.delete()
        verified = null
        offer = null
        error = 0
        progress = -1
    }
}

@Composable
fun UpdateDialog(model: UpdateViewModel) {
    val release = model.offer ?: return
    val context = LocalContext.current
    val downloading = model.progress >= 0
    val file = model.verified
    fun install() {
        val apk = model.verified ?: return
        if (!apk.isFile) {
            model.start(context)
            return
        }
        runCatching { context.startActivity(ApkUpdate.installIntent(context, apk)) }
            .onSuccess { model.error = 0 }
            .onFailure { model.error = R.string.apk_installer_failed }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (ApkUpdate.canInstall(context)) install() else model.error = R.string.apk_permission
    }
    val message = when {
        model.error != 0 -> stringResource(model.error)
        downloading -> stringResource(R.string.apk_progress, model.progress)
        file == null -> stringResource(R.string.apk_offer, release.size / 1048576.0)
        !ApkUpdate.canInstall(context) -> stringResource(R.string.apk_permission)
        else -> stringResource(R.string.apk_ready)
    }
    AppDialogCard(
        title = stringResource(R.string.apk_title, release.tag),
        subtitle = message,
        onDismiss = model::dismiss
    ) {
        if (downloading) {
            LinearProgressIndicator(progress = { model.progress.coerceIn(0, 100) / 100f })
        } else {
            val button = when {
                file == null -> R.string.apk_download
                ApkUpdate.canInstall(context) -> R.string.apk_install
                else -> R.string.apk_allow
            }
            PrimaryPillButton(text = stringResource(button), onClick = {
                when {
                    file == null -> model.start(context)
                    ApkUpdate.canInstall(context) -> install()
                    else -> runCatching {
                        permission.launch(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:${context.packageName}")))
                    }.onFailure { model.error = R.string.apk_installer_failed }
                }
            })
        }
        SecondaryPillButton(text = stringResource(if (downloading) R.string.apk_cancel else R.string.apk_later),
            onClick = model::dismiss)
    }
}
