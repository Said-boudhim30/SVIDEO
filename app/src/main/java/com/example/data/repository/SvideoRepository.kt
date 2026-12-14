package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.db.ChapterEntity
import com.example.data.db.FolderEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistVideoCrossRef
import com.example.data.db.SvideoDao
import com.example.data.db.VideoEntity
import com.example.data.db.VideoNoteEntity
import com.example.data.db.WatchHistoryEntity
import com.example.data.media.M3uAndFrameHelper
import com.example.data.media.MediaMetadataHelper
import com.example.widget.SvideoWidgetUpdater
import kotlinx.coroutines.flow.Flow

class SvideoRepository(
    private val context: Context,
    private val dao: SvideoDao
) {
    val publicVideos: Flow<List<VideoEntity>> = dao.observePublicVideos()
    val vaultVideos: Flow<List<VideoEntity>> = dao.observeVaultVideos()
    val continueWatching: Flow<List<VideoEntity>> = dao.observeContinueWatching()
    val favorites: Flow<List<VideoEntity>> = dao.observeFavorites()
    val kidsVideos: Flow<List<VideoEntity>> = dao.observeKidsVideos()
    val folders: Flow<List<FolderEntity>> = dao.observeFolders()
    val playlists: Flow<List<PlaylistEntity>> = dao.observePlaylists()
    val playlistLinks: Flow<List<PlaylistVideoCrossRef>> = dao.observePlaylistLinks()
    val watchHistory: Flow<List<WatchHistoryEntity>> = dao.observeWatchHistory()

    fun observeChapters(videoId: Long): Flow<List<ChapterEntity>> = dao.observeChaptersForVideo(videoId)

    fun observeNotes(videoId: Long): Flow<List<VideoNoteEntity>> = dao.observeNotesForVideo(videoId)

    suspend fun getVideoById(id: Long): VideoEntity? = dao.getVideoById(id)

    suspend fun ensureInitialCatalogIfEmpty() {
        dao.removeLegacySampleStreams()
        dao.removeLegacySampleFolders()
        if (dao.countAllVideos() > 0) return

        val natureUri = "android.resource://${context.packageName}/${com.example.R.raw.nature_preview}"
        val natureVideo = VideoEntity(
            uriString = natureUri,
            title = "Atlas Nature — 720p Preview",
            folderName = "Nature Preview",
            category = "Nature",
            durationMs = 8_000L,
            width = 1280,
            height = 720,
            mimeType = "video/mp4",
            sizeBytes = 465_000L,
            isStream = false,
            isKidFriendly = true
        )

        val videoId = dao.insertVideo(natureVideo)
        if (videoId > 0) {
            dao.insertChapter(ChapterEntity(videoId = videoId, title = "Golden Horizon", positionMs = 0L))
            dao.insertChapter(ChapterEntity(videoId = videoId, title = "Atlas Mountain Peaks", positionMs = 4_000L))
            syncFolderStats("Nature Preview", sourceType = "Built-in")

            val playlistId = dao.insertPlaylist(
                PlaylistEntity(
                    name = "Nature Collection",
                    description = "Built-in nature preview"
                )
            )
            dao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId = playlistId, videoId = videoId))
        }
        SvideoWidgetUpdater.updateAllWidgets(context)
    }

    private suspend fun syncFolderStats(
        folderName: String,
        treeUriString: String = "folder://$folderName",
        sourceType: String = "Device"
    ) {
        val count = dao.countVideosInFolder(folderName)
        if (count <= 0) return
        val totalSize = dao.sumSizeInFolder(folderName)
        val existing = dao.getFolderByName(folderName)
        if (existing != null) {
            dao.insertFolder(
                existing.copy(
                    videoCount = count,
                    totalSizeBytes = totalSize
                )
            )
        } else {
            dao.insertFolder(
                FolderEntity(
                    treeUriString = treeUriString,
                    name = folderName,
                    sourceType = sourceType,
                    videoCount = count,
                    totalSizeBytes = totalSize
                )
            )
        }
    }

    suspend fun importPickedVideos(
        uris: List<Uri>,
        folderName: String = "Auto",
        inVault: Boolean = false
    ): List<Long> {
        val ids = mutableListOf<Long>()
        val touchedFolders = mutableSetOf<String>()
        for (uri in uris) {
            val existing = dao.getVideoByUri(uri.toString())
            if (existing != null) {
                if (inVault && !existing.isInVault) {
                    dao.setInVault(existing.id, true)
                }
                ids.add(existing.id)
                if (!existing.isInVault) touchedFolders.add(existing.folderName)
                continue
            }
            val entity = MediaMetadataHelper.extractVideoEntity(
                context = context,
                uri = uri,
                folderName = folderName,
                category = "Local",
                isInVault = inVault
            )
            val newId = dao.insertVideo(entity)
            if (newId > 0) {
                ids.add(newId)
                if (!inVault) touchedFolders.add(entity.folderName)
            }
        }
        touchedFolders.forEach { fName -> syncFolderStats(fName) }
        SvideoWidgetUpdater.updateAllWidgets(context)
        return ids
    }

    suspend fun importFolderTree(treeUri: Uri): Int {
        val (_, scanned) = MediaMetadataHelper.scanDocumentTreeVideos(context, treeUri)
        var added = 0
        val touchedFolders = mutableSetOf<String>()
        for (item in scanned) {
            val newId = dao.insertVideo(item)
            if (newId > 0) added++
            touchedFolders.add(item.folderName)
        }
        touchedFolders.forEach { fName ->
            syncFolderStats(fName, treeUriString = "$treeUri#$fName", sourceType = "Device")
        }
        SvideoWidgetUpdater.updateAllWidgets(context)
        return added
    }

    /**
     * Re-scans all persisted SAF DocumentTree folders so newly added files on phone appear automatically.
     */
    suspend fun refreshLinkedFolders(): Int {
        val savedFolders = dao.getFoldersSync()
        val uniqueTreeStrings = savedFolders
            .map { it.treeUriString.substringBefore('#') }
            .filter { it.startsWith("content://") }
            .distinct()

        if (uniqueTreeStrings.isEmpty()) return 0

        var newlyAdded = 0
        val touchedFolders = mutableSetOf<String>()
        for (rawTree in uniqueTreeStrings) {
            runCatching {
                val treeUri = Uri.parse(rawTree)
                val (_, scanned) = MediaMetadataHelper.scanDocumentTreeVideos(context, treeUri)
                for (item in scanned) {
                    val newId = dao.insertVideo(item)
                    if (newId > 0) newlyAdded++
                    touchedFolders.add(item.folderName)
                }
                touchedFolders.forEach { fName ->
                    syncFolderStats(fName, treeUriString = "$treeUri#$fName", sourceType = "Device")
                }
            }
        }
        if (newlyAdded > 0) {
            SvideoWidgetUpdater.updateAllWidgets(context)
        }
        return newlyAdded
    }

    suspend fun addStreamUrl(url: String, title: String, category: String = "Streams"): Long? {
        val trimmed = url.trim()
        val lower = trimmed.lowercase()
        if (!lower.startsWith("https://") &&
            !lower.startsWith("http://") &&
            !lower.startsWith("rtsp://") &&
            !lower.startsWith("rtmp://")
        ) {
            return null
        }
        val safeTitle = title.ifBlank { trimmed.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" } }
        val existing = dao.getVideoByUri(trimmed)
        if (existing != null) return existing.id

        val entity = VideoEntity(
            uriString = trimmed,
            title = safeTitle,
            folderName = "Network Streams",
            category = category,
            mimeType = if (trimmed.contains(".m3u8", true)) "application/x-mpegURL" else "video/mp4",
            isStream = true
        )
        val id = dao.insertVideo(entity)
        syncFolderStats("Network Streams", sourceType = "Streams")
        return if (id > 0) id else dao.getVideoByUri(trimmed)?.id
    }

    suspend fun importM3uPlaylist(uri: Uri): List<Long> {
        val entries = M3uAndFrameHelper.readM3uUri(context, uri)
        if (entries.isEmpty()) return emptyList()

        val playlistName = MediaMetadataHelper.queryDisplayName(context, uri)
            ?.substringBeforeLast('.')
            ?.takeIf { it.isNotBlank() }
            ?: "IPTV Channels"
        val playlistId = dao.insertPlaylist(
            PlaylistEntity(name = playlistName, description = "Imported M3U (${entries.size} streams)")
        )

        val importedIds = mutableListOf<Long>()
        for (entry in entries.take(150)) {
            val existing = dao.getVideoByUri(entry.url)
            val vidId = if (existing != null) {
                existing.id
            } else {
                dao.insertVideo(
                    VideoEntity(
                        uriString = entry.url,
                        title = entry.title,
                        folderName = "IPTV / M3U",
                        category = "Streams",
                        mimeType = if (entry.url.contains(".m3u8", true)) "application/x-mpegURL" else "video/mp4",
                        isStream = true
                    )
                )
            }
            if (vidId > 0) {
                importedIds.add(vidId)
                dao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId = playlistId, videoId = vidId))
            }
        }
        syncFolderStats("IPTV / M3U", sourceType = "Streams")
        SvideoWidgetUpdater.updateAllWidgets(context)
        return importedIds
    }

    suspend fun savePlaybackProgress(
        videoId: Long,
        positionMs: Long,
        durationMs: Long,
        sessionWatchedMs: Long,
        refreshWidgets: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        dao.updatePlaybackProgress(videoId, positionMs, durationMs, now)
        if (sessionWatchedMs >= 3000L) {
            val video = dao.getVideoById(videoId) ?: return
            dao.insertWatchHistory(
                WatchHistoryEntity(
                    videoId = video.id,
                    videoTitle = video.title,
                    videoUri = video.uriString,
                    category = video.category,
                    watchedDurationMs = sessionWatchedMs,
                    videoDurationMs = if (durationMs > 0) durationMs else video.durationMs,
                    lastPositionMs = positionMs,
                    watchedAt = now
                )
            )
        }
        if (refreshWidgets) {
            SvideoWidgetUpdater.updateAllWidgets(context)
        }
    }

    suspend fun toggleFavorite(videoId: Long, isFavorite: Boolean) {
        dao.setFavorite(videoId, isFavorite)
        SvideoWidgetUpdater.updateAllWidgets(context)
    }

    suspend fun setInVault(videoId: Long, inVault: Boolean) {
        dao.setInVault(videoId, inVault)
        SvideoWidgetUpdater.updateAllWidgets(context)
    }

    suspend fun setSubtitleUri(videoId: Long, subtitleUri: String?) = dao.setSubtitleUri(videoId, subtitleUri)

    suspend fun deleteVideo(videoId: Long) {
        dao.deleteVideoById(videoId)
        SvideoWidgetUpdater.updateAllWidgets(context)
    }

    suspend fun deleteFolder(folderId: Long) = dao.deleteFolder(folderId)

    suspend fun createPlaylist(name: String, description: String): Long =
        dao.insertPlaylist(PlaylistEntity(name = name.trim(), description = description.trim()))

    suspend fun renamePlaylist(playlistId: Long, name: String, description: String) =
        dao.updatePlaylist(playlistId, name.trim(), description.trim())

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)

    suspend fun addVideoToPlaylist(playlistId: Long, videoId: Long) =
        dao.addVideoToPlaylist(PlaylistVideoCrossRef(playlistId = playlistId, videoId = videoId))

    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) =
        dao.removeVideoFromPlaylist(playlistId, videoId)

    suspend fun addChapter(videoId: Long, title: String, positionMs: Long) =
        dao.insertChapter(ChapterEntity(videoId = videoId, title = title.trim(), positionMs = positionMs))

    suspend fun deleteChapter(chapterId: Long) = dao.deleteChapter(chapterId)

    suspend fun addVideoNote(videoId: Long, text: String, timestampMs: Long) =
        dao.insertVideoNote(
            VideoNoteEntity(
                videoId = videoId,
                author = "SAID BOUDHIM",
                text = text.trim(),
                timestampMs = timestampMs
            )
        )

    suspend fun deleteVideoNote(noteId: Long) = dao.deleteVideoNote(noteId)

    suspend fun clearWatchHistory() {
        dao.clearWatchHistory()
        SvideoWidgetUpdater.updateAllWidgets(context)
    }
}
