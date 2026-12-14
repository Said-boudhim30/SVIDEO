package com.example.data.media

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.db.VideoEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object MediaMetadataHelper {

    private val videoExtensions = setOf("mp4", "mkv", "webm", "mov", "avi", "3gp", "m4v", "ts", "flv", "wmv")

    private fun isVideoFile(name: String, mime: String): Boolean {
        if (mime.startsWith("video/", ignoreCase = true)) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in videoExtensions
    }

    fun queryDisplayName(context: Context, uri: Uri): String? {
        try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        val name = cursor.getString(idx)
                        if (!name.isNullOrBlank()) return name
                    }
                }
            }
        } catch (_: Throwable) {
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    fun resolveFolderName(context: Context, uri: Uri, fallback: String): String {
        try {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                val docId = DocumentsContract.getDocumentId(uri)
                // e.g. "primary:Movies/Action/clip.mp4" or "primary:Download/file.mp4"
                if (docId.contains(':')) {
                    val path = docId.substringAfter(':').trim('/')
                    val parent = path.substringBeforeLast('/', "")
                    if (parent.isNotBlank()) {
                        val leaf = parent.substringAfterLast('/')
                        return when (leaf.lowercase()) {
                            "download", "downloads" -> "Downloads"
                            "movies" -> "Movies"
                            "camera" -> "Camera"
                            "dcim" -> "DCIM"
                            else -> leaf
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        // Check MediaStore BUCKET_DISPLAY_NAME / RELATIVE_PATH for this specific granted URI (zero extra permissions)
        try {
            val cols = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf(MediaStore.Video.Media.BUCKET_DISPLAY_NAME, MediaStore.Video.Media.RELATIVE_PATH)
            } else {
                arrayOf(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            }
            context.contentResolver.query(uri, cols, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val bucketIdx = c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                    if (bucketIdx >= 0) {
                        val bucket = c.getString(bucketIdx)
                        if (!bucket.isNullOrBlank()) return bucket
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val relIdx = c.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                        if (relIdx >= 0) {
                            val rel = c.getString(relIdx)?.trim('/')
                            if (!rel.isNullOrBlank()) return rel.substringAfterLast('/')
                        }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        return fallback
    }

    suspend fun extractVideoEntity(
        context: Context,
        uri: Uri,
        folderName: String = "Auto",
        category: String = "Local",
        isInVault: Boolean = false
    ): VideoEntity = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Throwable) {
            // Photo Picker URIs may grant transient read access without persistable permission
        }

        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Video"
        var sizeBytes = 0L
        val mimeType = resolver.getType(uri) ?: "video/mp4"

        try {
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        displayName = cursor.getString(nameIdx) ?: displayName
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx)
                    }
                }
            }
        } catch (_: Throwable) {
        }

        val resolvedFolder = if (folderName == "Auto") {
            resolveFolderName(context, uri, fallback = "Phone Videos")
        } else {
            folderName
        }

        var durationMs = 0L
        var width = 0
        var height = 0
        var bitrate = 0

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull() ?: 0
            bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                ?.toIntOrNull() ?: 0
            val titleMeta = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
            if (!titleMeta.isNullOrBlank()) {
                displayName = titleMeta
            }
        } catch (_: Throwable) {
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }

        val cleanTitle = displayName.substringBeforeLast('.').ifBlank { displayName }

        VideoEntity(
            uriString = uri.toString(),
            title = cleanTitle,
            folderName = resolvedFolder,
            category = category,
            durationMs = durationMs,
            width = width,
            height = height,
            bitrate = bitrate,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            isInVault = isInVault,
            isStream = false
        )
    }

    suspend fun scanDocumentTreeVideos(
        context: Context,
        treeUri: Uri
    ): Pair<String, List<VideoEntity>> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        try {
            resolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Throwable) {
        }

        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootFolderName = rootDocId.substringAfterLast(':').substringAfterLast('/').ifBlank { "Folder" }

        val videos = mutableListOf<VideoEntity>()
        val subDirs = mutableListOf<Pair<String, String>>() // docId, name
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        fun scanDirectory(docId: String, folderLabel: String, collectSubdirs: Boolean) {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            try {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext() && videos.size < 150) {
                        val childId = if (idCol >= 0) cursor.getString(idCol) else null
                        if (childId.isNullOrBlank()) continue
                        val name = (if (nameCol >= 0) cursor.getString(nameCol) else null) ?: "Video"
                        val mime = (if (mimeCol >= 0) cursor.getString(mimeCol) else null) ?: ""
                        val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (collectSubdirs && !name.startsWith(".") && subDirs.size < 15) {
                                subDirs.add(childId to name)
                            }
                        } else if (isVideoFile(name, mime)) {
                            val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                            videos.add(
                                VideoEntity(
                                    uriString = fileUri.toString(),
                                    title = name.substringBeforeLast('.'),
                                    folderName = folderLabel,
                                    category = "Local",
                                    mimeType = if (mime.startsWith("video/")) mime else "video/mp4",
                                    sizeBytes = size,
                                    isStream = false
                                )
                            )
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }

        scanDirectory(rootDocId, rootFolderName, collectSubdirs = true)
        for ((subId, subName) in subDirs) {
            if (videos.size >= 150) break
            scanDirectory(subId, subName, collectSubdirs = false)
        }

        rootFolderName to videos
    }
}
