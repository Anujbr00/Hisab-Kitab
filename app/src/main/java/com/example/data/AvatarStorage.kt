package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Metadata for each built-in generated 3D human portrait avatar option. */
data class AvatarPreset(
    val id: String,
    val label: String,
    val isFemale: Boolean
)

val MaleAvatarPresets: List<AvatarPreset> = (1..15).map { i ->
    val num = i.toString().padStart(2, '0')
    AvatarPreset(id = "male_$num", label = "Male $i", isFemale = false)
}

val FemaleAvatarPresets: List<AvatarPreset> = (1..15).map { i ->
    val num = i.toString().padStart(2, '0')
    AvatarPreset(id = "female_$num", label = "Female $i", isFemale = true)
}

val AvatarPresets: List<AvatarPreset> = MaleAvatarPresets + FemaleAvatarPresets

/** Maps any legacy animal or vector avatar IDs to the new generated portrait IDs seamlessly. */
fun normalizeAvatarPreset(id: String): String = when (id) {
    "" -> ""
    "fox", "alex" -> "male_01"
    "cat", "maya" -> "female_01"
    "panda", "arjun" -> "male_03"
    "bear", "kabir" -> "male_11"
    "owl", "zoya" -> "female_04"
    "bunny", "priya" -> "female_02"
    "frog", "dev" -> "male_12"
    "shiba", "nina" -> "female_11"
    else -> if (AvatarPresets.any { it.id == id }) id else "male_01"
}

/** Deterministic profile avatar for verified app users who don't have a synced photo. */
fun profilePresetForName(name: String): String {
    val idx = (name.trim().lowercase().hashCode() and Int.MAX_VALUE) % AvatarPresets.size
    return AvatarPresets[idx].id
}

/**
 * Handles saving, downsampling, caching, and deleting user-picked avatar photos
 * strictly inside app-internal storage (no storage permissions required).
 */
object AvatarStorage {
    private const val DIR_NAME = "avatars"
    private const val MAX_DIMENSION = 320
    private val cache = LruCache<String, ImageBitmap>(32)

    private fun avatarsDir(context: Context): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /** Copies and downsamples a photo selected via Android Photo Picker into internal storage. */
    suspend fun savePickedPhoto(context: Context, uri: Uri, ownerKey: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                while (bounds.outWidth / sampleSize > MAX_DIMENSION * 2 ||
                    bounds.outHeight / sampleSize > MAX_DIMENSION * 2
                ) {
                    sampleSize *= 2
                }

                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(
                        stream,
                        null,
                        BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    )
                } ?: return@runCatching null

                val rotation = resolver.openInputStream(uri)?.use { stream ->
                    runCatching {
                        val exif = ExifInterface(stream)
                        when (exif.getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )) {
                            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                            else -> 0f
                        }
                    }.getOrDefault(0f)
                } ?: 0f

                val rotated = if (rotation != 0f) {
                    val m = Matrix().apply { postRotate(rotation) }
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                } else {
                    decoded
                }

                // Center-crop to a clean square before saving
                val size = minOf(rotated.width, rotated.height)
                val x = (rotated.width - size) / 2
                val y = (rotated.height - size) / 2
                val square = Bitmap.createBitmap(rotated, x, y, size, size)
                val scaled = if (size > MAX_DIMENSION) {
                    Bitmap.createScaledBitmap(square, MAX_DIMENSION, MAX_DIMENSION, true)
                } else {
                    square
                }

                val fileName = "${ownerKey}_${System.currentTimeMillis()}.jpg"
                val outFile = File(avatarsDir(context), fileName)
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }

                cache.put(outFile.absolutePath, scaled.asImageBitmap())
                if (rotated !== decoded) decoded.recycle()
                if (square !== rotated) rotated.recycle()
                if (scaled !== square) square.recycle()
                outFile.absolutePath
            }.getOrNull()
        }

    fun loadBitmap(path: String): ImageBitmap? {
        if (path.isBlank()) return null
        cache.get(path)?.let { return it }
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()?.also {
                cache.put(path, it)
            }
        }.getOrNull()
    }

    fun deleteFileQuietly(path: String) {
        if (path.isBlank()) return
        cache.remove(path)
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }
}
