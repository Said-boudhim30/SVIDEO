package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "videos",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class VideoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val uriString: String,
    val title: String,
    val folderName: String,
    val category: String,
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Int = 0,
    val mimeType: String = "video/mp4",
    val sizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val isInVault: Boolean = false,
    val isKidFriendly: Boolean = false,
    val isStream: Boolean = false,
    val subtitleUri: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L,
    val watchCount: Int = 0
)

@Entity(
    tableName = "folders",
    indices = [Index(value = ["treeUriString"], unique = true)]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val treeUriString: String,
    val name: String,
    val sourceType: String, // "Device", "Streams", "Safe"
    val videoCount: Int = 0,
    val totalSizeBytes: Long = 0L,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_videos",
    primaryKeys = ["playlistId", "videoId"]
)
data class PlaylistVideoCrossRef(
    val playlistId: Long,
    val videoId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "chapters")
data class ChapterEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: Long,
    val title: String,
    val positionMs: Long
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: Long,
    val videoTitle: String,
    val videoUri: String,
    val category: String,
    val watchedDurationMs: Long,
    val videoDurationMs: Long,
    val lastPositionMs: Long,
    val watchedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_notes")
data class VideoNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val videoId: Long,
    val author: String = "SAID BOUDHIM",
    val text: String,
    val timestampMs: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)
