package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request

internal object ApkUpdate {
    private const val maxBytes = 128L * 1024 * 1024
    private val digestPattern = Regex("sha256:[0-9a-f]{64}")

    fun trusted(release: ReleaseUpdates.Release): Boolean {
        val prefix = "https://github.com/Anujbr00/Hisab-Kitab/releases/download/${release.tag}/"
        return ReleaseUpdates.versionCodeFor(release.tag) != null &&
            release.download.startsWith(prefix) &&
            release.download.removePrefix(prefix).matches(Regex("[A-Za-z0-9_.-]+[.]apk")) &&
            release.size in 1..maxBytes && digestPattern.matches(release.digest)
    }

    internal fun copyVerified(input: InputStream, output: File, release: ReleaseUpdates.Release, progress: (Int) -> Unit) {
        require(trusted(release))
        val hash = MessageDigest.getInstance("SHA-256")
        var count = 0L
        var last = -1
        val buffer = ByteArray(64 * 1024)
        output.outputStream().buffered().use { sink ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                count += read
                require(count <= release.size)
                hash.update(buffer, 0, read)
                sink.write(buffer, 0, read)
                val percent = (100 * count / release.size).toInt()
                if (percent != last) {
                    progress(percent)
                    last = percent
                }
            }
        }
        val actual = hash.digest().joinToString("") { "%02x".format(it) }
        require(count == release.size && release.digest == "sha256:$actual")
    }

    @Suppress("DEPRECATION")
    private fun verifyPackage(context: Context, file: File, tag: String) {
        val manager = context.packageManager
        val modern = Build.VERSION.SDK_INT >= 28
        val flags = if (modern) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val apk = requireNotNull(manager.getPackageArchiveInfo(file.path, flags))
        val installed = manager.getPackageInfo(context.packageName, flags)
        val version = PackageInfoCompat.getLongVersionCode(apk)
        require(apk.packageName == context.packageName)
        require(version == ReleaseUpdates.versionCodeFor(tag)?.toLong() &&
            version > PackageInfoCompat.getLongVersionCode(installed))
        fun signers(info: PackageInfo) = if (Build.VERSION.SDK_INT >= 28)
            info.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        else info.signatures?.toSet().orEmpty()
        val current = signers(installed)
        require(current.isNotEmpty() && signers(apk) == current)
    }

    suspend fun download(context: Context, release: ReleaseUpdates.Release, progress: (Int) -> Unit): File =
        withContext(Dispatchers.IO) {
            require(trusted(release))
            val folder = File(context.cacheDir, "updates")
            check(folder.isDirectory || folder.mkdirs())
            folder.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
                ?.forEach { it.delete() }
            val request = Request.Builder().url(release.download).build()
            val call = ReleaseUpdates.client.newCall(request)
            val temp = File.createTempFile("hisab-", ".apk", folder)
            val cancel = launch(start = CoroutineStart.UNDISPATCHED) {
                try { awaitCancellation() } finally { call.cancel() }
            }
            try {
                call.execute().use { response ->
                    check(response.code == 200 && response.request.url.isHttps)
                    val body = checkNotNull(response.body)
                    require(body.contentLength() == -1L || body.contentLength() == release.size)
                    copyVerified(body.byteStream(), temp, release) {
                        ensureActive()
                        progress(it)
                    }
                }
                verifyPackage(context, temp, release.tag)
                ensureActive()
                temp
            } catch (error: Throwable) {
                temp.delete()
                throw error
            } finally {
                cancel.cancel()
            }
        }

    fun canInstall(context: Context) = Build.VERSION.SDK_INT < 26 ||
        context.packageManager.canRequestPackageInstalls()

    @Suppress("DEPRECATION")
    fun installIntent(context: Context, file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_INSTALL_PACKAGE, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
