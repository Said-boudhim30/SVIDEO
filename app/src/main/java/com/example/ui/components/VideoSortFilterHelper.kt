package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.VideoEntity
import com.example.ui.i18n.SvideoStrings
import java.util.Locale

enum class VideoSortOption {
    NEWEST,
    NAME_ASC,
    NAME_DESC,
    DURATION_DESC,
    SIZE_DESC,
    TYPE_FORMAT,
    FOLDER
}

enum class VideoTypeFilter {
    ALL,
    MP4,
    MKV,
    WEBM,
    STREAM,
    PORTRAIT,
    LANDSCAPE
}

object VideoSortFilterEngine {

    fun videoFormatTag(video: VideoEntity): String {
        val uriLower = video.uriString.lowercase(Locale.US)
        val mimeLower = video.mimeType.lowercase(Locale.US)
        return when {
            uriLower.contains(".m3u8") || mimeLower.contains("mpegurl") -> "HLS"
            uriLower.startsWith("rtsp://") -> "RTSP"
            uriLower.startsWith("rtmp://") -> "RTMP"
            video.isStream -> "STREAM"
            uriLower.contains(".mkv") || mimeLower.contains("matroska") -> "MKV"
            uriLower.contains(".webm") || mimeLower.contains("webm") -> "WEBM"
            uriLower.contains(".mov") || mimeLower.contains("quicktime") -> "MOV"
            uriLower.contains(".avi") || mimeLower.contains("avi") -> "AVI"
            mimeLower.contains("mp4") || uriLower.contains(".mp4") || uriLower.contains(".m4v") -> "MP4"
            else -> mimeLower.substringAfter('/', "VIDEO").uppercase(Locale.US)
        }
    }

    fun filterAndSort(
        videos: List<VideoEntity>,
        query: String = "",
        folderIsolation: String? = null,
        typeFilter: VideoTypeFilter = VideoTypeFilter.ALL,
        sortOption: VideoSortOption = VideoSortOption.NEWEST
    ): List<VideoEntity> {
        val filtered = videos.filter { v ->
            val matchesQuery = query.isBlank() ||
                v.title.contains(query, ignoreCase = true) ||
                v.folderName.contains(query, ignoreCase = true) ||
                v.category.contains(query, ignoreCase = true) ||
                videoFormatTag(v).contains(query, ignoreCase = true)

            val matchesFolder = folderIsolation.isNullOrBlank() ||
                v.folderName.equals(folderIsolation, ignoreCase = true)

            val tag = videoFormatTag(v)
            val matchesType = when (typeFilter) {
                VideoTypeFilter.ALL -> true
                VideoTypeFilter.MP4 -> tag == "MP4"
                VideoTypeFilter.MKV -> tag == "MKV"
                VideoTypeFilter.WEBM -> tag == "WEBM"
                VideoTypeFilter.STREAM -> v.isStream || tag in setOf("HLS", "RTSP", "RTMP", "STREAM")
                VideoTypeFilter.PORTRAIT -> v.height > v.width && v.width > 0
                VideoTypeFilter.LANDSCAPE -> v.width > 0 && v.width >= v.height
            }
            matchesQuery && matchesFolder && matchesType
        }

        return when (sortOption) {
            VideoSortOption.NEWEST -> filtered.sortedByDescending { it.addedAt }
            VideoSortOption.NAME_ASC -> filtered.sortedBy { it.title.lowercase(Locale.ROOT) }
            VideoSortOption.NAME_DESC -> filtered.sortedByDescending { it.title.lowercase(Locale.ROOT) }
            VideoSortOption.DURATION_DESC -> filtered.sortedByDescending { it.durationMs }
            VideoSortOption.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            VideoSortOption.TYPE_FORMAT -> filtered.sortedWith(
                compareBy<VideoEntity> { videoFormatTag(it) }.thenBy { it.title.lowercase(Locale.ROOT) }
            )
            VideoSortOption.FOLDER -> filtered.sortedWith(
                compareBy<VideoEntity> { it.folderName.lowercase(Locale.ROOT) }.thenBy { it.title.lowercase(Locale.ROOT) }
            )
        }
    }

    fun groupByFolder(videos: List<VideoEntity>): List<Pair<String, List<VideoEntity>>> {
        return videos
            .groupBy { it.folderName.ifBlank { "Other" } }
            .entries
            .sortedBy { it.key.lowercase(Locale.ROOT) }
            .map { it.key to it.value }
    }
}

@Composable
fun VideoSortFilterToolbar(
    strings: SvideoStrings,
    sortOption: VideoSortOption,
    onSelectSort: (VideoSortOption) -> Unit,
    typeFilter: VideoTypeFilter,
    onSelectType: (VideoTypeFilter) -> Unit,
    availableFolders: List<String> = emptyList(),
    selectedFolder: String? = null,
    onSelectFolder: ((String?) -> Unit)? = null,
    groupByFolder: Boolean? = null,
    onToggleGroupByFolder: ((Boolean) -> Unit)? = null,
    onPlayAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showSortMenu by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }
    var showFolderMenu by remember { mutableStateOf(false) }

    val sortLabel = when (sortOption) {
        VideoSortOption.NEWEST -> strings.sortNewest
        VideoSortOption.NAME_ASC -> strings.sortNameAz
        VideoSortOption.NAME_DESC -> strings.sortNameZa
        VideoSortOption.DURATION_DESC -> strings.sortDuration
        VideoSortOption.SIZE_DESC -> strings.sortSize
        VideoSortOption.TYPE_FORMAT -> strings.sortTypeFormat
        VideoSortOption.FOLDER -> strings.sortFolder
    }

    val typeLabel = when (typeFilter) {
        VideoTypeFilter.ALL -> strings.allTypes
        VideoTypeFilter.MP4 -> "MP4"
        VideoTypeFilter.MKV -> "MKV"
        VideoTypeFilter.WEBM -> "WEBM"
        VideoTypeFilter.STREAM -> strings.streamsChip
        VideoTypeFilter.PORTRAIT -> strings.portraitType
        VideoTypeFilter.LANDSCAPE -> strings.landscapeType
    }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Box {
                FilterChip(
                    selected = sortOption != VideoSortOption.NEWEST,
                    onClick = { showSortMenu = true },
                    leadingIcon = { Icon(Icons.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("${strings.sortByLabel}: $sortLabel") },
                    modifier = Modifier.testTag("sort_dropdown_chip")
                )
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    val options = listOf(
                        VideoSortOption.NEWEST to strings.sortNewest,
                        VideoSortOption.NAME_ASC to strings.sortNameAz,
                        VideoSortOption.NAME_DESC to strings.sortNameZa,
                        VideoSortOption.DURATION_DESC to strings.sortDuration,
                        VideoSortOption.SIZE_DESC to strings.sortSize,
                        VideoSortOption.TYPE_FORMAT to strings.sortTypeFormat,
                        VideoSortOption.FOLDER to strings.sortFolder
                    )
                    options.forEach { (opt, lbl) ->
                        DropdownMenuItem(
                            text = { Text(lbl) },
                            trailingIcon = if (sortOption == opt) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                onSelectSort(opt)
                                showSortMenu = false
                            }
                        )
                    }
                }
            }
        }

        item {
            Box {
                FilterChip(
                    selected = typeFilter != VideoTypeFilter.ALL,
                    onClick = { showTypeMenu = true },
                    leadingIcon = { Icon(Icons.Filled.Category, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(typeLabel) },
                    modifier = Modifier.testTag("type_filter_chip")
                )
                DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                    val types = listOf(
                        VideoTypeFilter.ALL to strings.allTypes,
                        VideoTypeFilter.MP4 to "MP4",
                        VideoTypeFilter.MKV to "MKV",
                        VideoTypeFilter.WEBM to "WEBM",
                        VideoTypeFilter.STREAM to strings.streamsChip,
                        VideoTypeFilter.PORTRAIT to strings.portraitType,
                        VideoTypeFilter.LANDSCAPE to strings.landscapeType
                    )
                    types.forEach { (tf, lbl) ->
                        DropdownMenuItem(
                            text = { Text(lbl) },
                            trailingIcon = if (typeFilter == tf) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                onSelectType(tf)
                                showTypeMenu = false
                            }
                        )
                    }
                }
            }
        }

        if (onSelectFolder != null && availableFolders.isNotEmpty()) {
            item {
                Box {
                    FilterChip(
                        selected = !selectedFolder.isNullOrBlank(),
                        onClick = { showFolderMenu = true },
                        leadingIcon = { Icon(Icons.Filled.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(selectedFolder ?: strings.filterByFolder) },
                        modifier = Modifier.testTag("folder_isolation_chip")
                    )
                    DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
                        DropdownMenuItem(
                            text = { Text(strings.filterByFolder) },
                            trailingIcon = if (selectedFolder.isNullOrBlank()) {
                                { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            onClick = {
                                onSelectFolder(null)
                                showFolderMenu = false
                            }
                        )
                        availableFolders.distinct().sorted().forEach { folderName ->
                            DropdownMenuItem(
                                text = { Text(folderName) },
                                trailingIcon = if (selectedFolder.equals(folderName, ignoreCase = true)) {
                                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    onSelectFolder(folderName)
                                    showFolderMenu = false
                                }
                            )
                        }
                    }
                }
            }
        }

        if (groupByFolder != null && onToggleGroupByFolder != null) {
            item {
                FilterChip(
                    selected = groupByFolder,
                    onClick = { onToggleGroupByFolder(!groupByFolder) },
                    leadingIcon = { Icon(Icons.Filled.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.groupByFolder) },
                    modifier = Modifier.testTag("group_by_folder_chip")
                )
            }
        }

        if (onPlayAll != null) {
            item {
                FilterChip(
                    selected = false,
                    onClick = onPlayAll,
                    leadingIcon = { Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.playAll) },
                    modifier = Modifier.testTag("play_all_filtered_chip")
                )
            }
        }
    }
}
