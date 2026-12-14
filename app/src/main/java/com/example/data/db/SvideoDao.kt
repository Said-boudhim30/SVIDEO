package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SvideoDao {

    @Query("SELECT * FROM videos WHERE isInVault = 0 ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observePublicVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE isInVault = 1 ORDER BY addedAt DESC")
    fun observeVaultVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE isInVault = 0 AND lastPositionMs > 5000 ORDER BY lastPlayedAt DESC LIMIT 12")
    fun observeContinueWatching(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE isInVault = 0 AND isFavorite = 1 ORDER BY lastPlayedAt DESC, addedAt DESC")
    fun observeFavorites(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE isInVault = 0 AND isKidFriendly = 1 ORDER BY addedAt DESC")
    fun observeKidsVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: Long): VideoEntity?

    @Query("SELECT * FROM videos WHERE uriString = :uri LIMIT 1")
    suspend fun getVideoByUri(uri: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideo(video: VideoEntity): Long

    @Update
    suspend fun updateVideo(video: VideoEntity)

    @Query("UPDATE videos SET lastPositionMs = :positionMs, lastPlayedAt = :timestamp, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END WHERE id = :videoId")
    suspend fun updatePlaybackProgress(videoId: Long, positionMs: Long, durationMs: Long, timestamp: Long)

    @Query("UPDATE videos SET isFavorite = :favorite WHERE id = :videoId")
    suspend fun setFavorite(videoId: Long, favorite: Boolean)

    @Query("UPDATE videos SET isInVault = :inVault WHERE id = :videoId")
    suspend fun setInVault(videoId: Long, inVault: Boolean)

    @Query("UPDATE videos SET subtitleUri = :subtitleUri WHERE id = :videoId")
    suspend fun setSubtitleUri(videoId: Long, subtitleUri: String?)

    @Query("DELETE FROM videos WHERE id = :videoId")
    suspend fun deleteVideoById(videoId: Long)

    // Folders
    @Query("SELECT * FROM folders ORDER BY addedAt DESC")
    fun observeFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun getFoldersSync(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Query("DELETE FROM folders WHERE id = :folderId")
    suspend fun deleteFolder(folderId: Long)

    // Playlists
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_videos")
    fun observePlaylistLinks(): Flow<List<PlaylistVideoCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addVideoToPlaylist(crossRef: PlaylistVideoCrossRef)

    @Query("DELETE FROM playlist_videos WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeVideoFromPlaylist(playlistId: Long, videoId: Long)

    // Chapters
    @Query("SELECT * FROM chapters WHERE videoId = :videoId ORDER BY positionMs ASC")
    fun observeChaptersForVideo(videoId: Long): Flow<List<ChapterEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChapter(chapter: ChapterEntity): Long

    @Query("DELETE FROM chapters WHERE id = :chapterId")
    suspend fun deleteChapter(chapterId: Long)

    // Watch History
    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC LIMIT 100")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Insert
    suspend fun insertWatchHistory(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()

    @Query("SELECT COUNT(*) FROM videos")
    suspend fun countAllVideos(): Int

    @Query("DELETE FROM videos WHERE uriString LIKE '%commondatastorage.googleapis.com%'")
    suspend fun removeLegacySampleStreams()

    @Query("DELETE FROM folders WHERE treeUriString LIKE 'stream://%'")
    suspend fun removeLegacySampleFolders()

    @Query("SELECT * FROM videos WHERE isInVault = 0 ORDER BY lastPlayedAt DESC, addedAt DESC LIMIT 5")
    suspend fun getTopVideosSync(): List<VideoEntity>

    @Query("SELECT * FROM watch_history ORDER BY watchedAt DESC LIMIT 100")
    suspend fun getWatchHistorySync(): List<WatchHistoryEntity>

    @Query("SELECT COUNT(*) FROM videos WHERE isInVault = 0 AND isFavorite = 1")
    suspend fun countFavoritesSync(): Int

    @Query("SELECT COUNT(*) FROM videos WHERE isInVault = 0")
    suspend fun countPublicVideosSync(): Int

    @Query("SELECT * FROM folders WHERE name = :name LIMIT 1")
    suspend fun getFolderByName(name: String): FolderEntity?

    @Query("SELECT COUNT(*) FROM videos WHERE isInVault = 0 AND folderName = :folderName")
    suspend fun countVideosInFolder(folderName: String): Int

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM videos WHERE isInVault = 0 AND folderName = :folderName")
    suspend fun sumSizeInFolder(folderName: String): Long

    @Query("UPDATE playlists SET name = :name, description = :description WHERE id = :playlistId")
    suspend fun updatePlaylist(playlistId: Long, name: String, description: String)

    @Query("SELECT * FROM video_notes WHERE videoId = :videoId ORDER BY createdAt DESC")
    fun observeNotesForVideo(videoId: Long): Flow<List<VideoNoteEntity>>

    @Insert
    suspend fun insertVideoNote(note: VideoNoteEntity): Long

    @Query("DELETE FROM video_notes WHERE id = :noteId")
    suspend fun deleteVideoNote(noteId: Long)
}
