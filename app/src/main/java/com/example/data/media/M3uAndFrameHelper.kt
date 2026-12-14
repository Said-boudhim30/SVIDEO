package com.example.data.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class M3uEntry(
    val title: String,
    val url: String
)

object M3uAndFrameHelper {

    fun parseM3uContent(rawText: String): List<M3uEntry> {
        val entries = mutableListOf<M3uEntry>()
        var pendingTitle: String? = null

        rawText.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            when {
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    pendingTitle = line.substringAfterLast(',').trim().takeIf { it.isNotBlank() }
                }
                !line.startsWith("#") -> {
                    val lower = line.lowercase()
                    if (lower.startsWith("http://") ||
                        lower.startsWith("https://") ||
                        lower.startsWith("rtsp://") ||
                        lower.startsWith("rtmp://")
                    ) {
                        val title = pendingTitle ?: line.substringAfterLast('/').substringBefore('?').ifBlank { "Stream Channel" }
                        entries.add(M3uEntry(title = title, url = line))
                        pendingTitle = null
                    }
                }
            }
        }
        return entries
    }

    suspend fun readM3uUri(context: Context, uri: Uri): List<M3uEntry> = withContext(Dispatchers.IO) {
        val text = try {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } catch (_: Throwable) {
            null
        } ?: return@withContext emptyList()
        parseM3uContent(text)
    }

    suspend fun captureVideoFrameToGallery(
        context: Context,
        videoUriString: String,
        positionMs: Long
    ): Boolean = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var bitmap: Bitmap? = null
        try {
            val uri = Uri.parse(videoUriString)
            if (videoUriString.startsWith("http://", true) || videoUriString.startsWith("https://", true)) {
                retriever.setDataSource(videoUriString, emptyMap())
            } else {
                retriever.setDataSource(context, uri)
            }
            bitmap = retriever.getFrameAtTime(
                (positionMs.coerceAtLeast(0L)) * 1000L,
                MediaMetadataRetriever.OPTION_CLOSEST
            ) ?: retriever.frameAtTime
        } catch (_: Throwable) {
            bitmap = null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }

        val frame = bitmap ?: return@withContext false
        val fileName = "SVIDEO_${System.currentTimeMillis()}.png"

        return@withContext try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SVIDEO")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val outUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext false
                context.contentResolver.openOutputStream(outUri)?.use { os ->
                    frame.compress(Bitmap.CompressFormat.PNG, 95, os)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                context.contentResolver.update(outUri, values, null, null)
                true
            } else {
                val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "SVIDEO").apply { mkdirs() }
                val outFile = File(dir, fileName)
                FileOutputStream(outFile).use { os ->
                    frame.compress(Bitmap.CompressFormat.PNG, 95, os)
                }
                true
            }
        } catch (_: Throwable) {
            false
        } finally {
            frame.recycle()
        }
    }
}
