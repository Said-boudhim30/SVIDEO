package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistVideoCrossRef
import com.example.data.db.VideoEntity
import com.example.data.db.WatchHistoryEntity
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import com.example.hardware.StorageTelemetry
import com.example.ui.components.VideoListRowCard
import com.example.ui.components.VideoSortFilterEngine
import com.example.ui.components.VideoSortFilterToolbar
import com.example.ui.components.VideoSortOption
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.components.VideoTypeFilter
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDurationMs
import com.example.ui.i18n.SvideoStrings
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsAndHistoryScreen(
    strings: SvideoStrings,
    playlists: List<PlaylistEntity>,
    playlistLinks: List<PlaylistVideoCrossRef>,
    allVideos: List<VideoEntity>,
    favorites: List<VideoEntity>,
    watchHistory: List<WatchHistoryEntity>,
    storageTelemetry: StorageTelemetry,
    onCreatePlaylist: (String, String) -> Unit,
    onRenamePlaylist: (Long, String, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddVideoToPlaylist: (Long, Long) -> Unit,
    onRemoveVideoFromPlaylist: (Long, Long) -> Unit = { _, _ -> },
    onPlayVideo: (Long) -> Unit,
    onPlayVideoWithQueue: (Long, List<Long>, String?) -> Unit = { id, _, _ -> onPlayVideo(id) },
    onToggleFavorite: (VideoEntity) -> Unit,
    onClearHistory: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistEntity?>(null) }
    var detailPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }
    var playlistSortMode by remember { mutableIntStateOf(0) } // 0=Newest, 1=A-Z, 2=Most Videos
    var favSort by remember { mutableStateOf(VideoSortOption.NEWEST) }
    var favType by remember { mutableStateOf(VideoTypeFilter.ALL) }
    var favFolder by remember { mutableStateOf<String?>(null) }
    var offSort by remember { mutableStateOf(VideoSortOption.NEWEST) }
    var offType by remember { mutableStateOf(VideoTypeFilter.ALL) }
    var offFolder by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.playlistsTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (activeTab == 0) {
                Button(
                    onClick = { showCreateDialog = true },
                    modifier = Modifier.testTag("create_playlist_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.createPlaylist)
                }
            } else if (activeTab == 3 && watchHistory.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearHistory,
                    modifier = Modifier.testTag("clear_history_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.clearHistory)
                }
            }
        }

        ScrollableTabRow(selectedTabIndex = activeTab, edgePadding = 12.dp) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text(strings.myPlaylistsTab, maxLines = 1) },
                icon = { Icon(Icons.Filled.PlaylistPlay, contentDescription = null) }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text(strings.favoritesTab, maxLines = 1) },
                icon = { Icon(Icons.Filled.Favorite, contentDescription = null) }
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                text = { Text(strings.offlineStorageTab, maxLines = 1) },
                icon = { Icon(Icons.Filled.SdStorage, contentDescription = null) }
            )
            Tab(
                selected = activeTab == 3,
                onClick = { activeTab = 3 },
                text = { Text(strings.historyTab, maxLines = 1) },
                icon = { Icon(Icons.Filled.History, contentDescription = null) }
            )
        }

        when (activeTab) {
            0 -> {
                val sortedPlaylists = remember(playlists, playlistLinks, playlistSortMode) {
                    when (playlistSortMode) {
                        1 -> playlists.sortedBy { it.name.lowercase() }
                        2 -> playlists.sortedByDescending { pl -> playlistLinks.count { it.playlistId == pl.id } }
                        else -> playlists.sortedByDescending { it.createdAt }
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                0 to strings.sortNewest,
                                1 to strings.sortNameAz,
                                2 to "Most Videos"
                            ).forEach { (idx, lbl) ->
                                androidx.compose.material3.FilterChip(
                                    selected = playlistSortMode == idx,
                                    onClick = { playlistSortMode = idx },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                    }
                    val rows = sortedPlaylists.chunked(2)
                    items(rows) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { pl ->
                                val vidsInPlaylist = remember(playlistLinks, allVideos, pl.id) {
                                    playlistLinks
                                        .filter { it.playlistId == pl.id }
                                        .mapNotNull { link -> allVideos.find { it.id == link.videoId } }
                                }
                                val totalDuration = vidsInPlaylist.sumOf { it.durationMs }

                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { detailPlaylist = pl },
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                ) {
                                    Column {
                                        // 2x2 Thumbnail Collage Header (matching 79bc9664)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(126.dp)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            if (vidsInPlaylist.isEmpty()) {
                                                Box(
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        Icons.Filled.PlaylistPlay,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(44.dp)
                                                    )
                                                }
                                            } else {
                                                Column(modifier = Modifier.fillMaxSize()) {
                                                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                                        VideoThumbnailBox(
                                                            video = vidsInPlaylist[0],
                                                            showPlayIcon = false,
                                                            modifier = Modifier.weight(1f).fillMaxSize()
                                                        )
                                                        VideoThumbnailBox(
                                                            video = vidsInPlaylist.getOrElse(1) { vidsInPlaylist[0] },
                                                            showPlayIcon = false,
                                                            modifier = Modifier.weight(1f).fillMaxSize()
                                                        )
                                                    }
                                                    if (vidsInPlaylist.size > 2) {
                                                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                                            VideoThumbnailBox(
                                                                video = vidsInPlaylist[2],
                                                                showPlayIcon = false,
                                                                modifier = Modifier.weight(1f).fillMaxSize()
                                                            )
                                                            VideoThumbnailBox(
                                                                video = vidsInPlaylist.getOrElse(3) { vidsInPlaylist[0] },
                                                                showPlayIcon = false,
                                                                modifier = Modifier.weight(1f).fillMaxSize()
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Duration badge pill
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.Black.copy(alpha = 0.68f),
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(8.dp)
                                            ) {
                                                Text(
                                                    text = formatDurationMs(totalDuration),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }

                                            // Floating Shuffle icon button
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                                    .size(34.dp)
                                                    .clickable {
                                                        vidsInPlaylist.shuffled().firstOrNull()?.let { onPlayVideo(it.id) }
                                                    }
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Filled.Shuffle,
                                                        contentDescription = "Shuffle",
                                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(
                                                text = pl.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${vidsInPlaylist.size} videos",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                IconButton(
                                                    onClick = { renameTarget = pl },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = strings.renamePlaylist, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(
                                                    onClick = { vidsInPlaylist.firstOrNull()?.let { onPlayVideo(it.id) } },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play", modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(
                                                    onClick = { onDeletePlaylist(pl.id) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            1 -> {
                val favFolders = remember(favorites) { favorites.map { it.folderName }.distinct().sorted() }
                val sortedFavs = remember(favorites, favSort, favType, favFolder) {
                    VideoSortFilterEngine.filterAndSort(
                        videos = favorites,
                        folderIsolation = favFolder,
                        typeFilter = favType,
                        sortOption = favSort
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (favorites.isNotEmpty()) {
                        item {
                            VideoSortFilterToolbar(
                                strings = strings,
                                sortOption = favSort,
                                onSelectSort = { favSort = it },
                                typeFilter = favType,
                                onSelectType = { favType = it },
                                availableFolders = favFolders,
                                selectedFolder = favFolder,
                                onSelectFolder = { favFolder = it },
                                onPlayAll = if (sortedFavs.isNotEmpty()) {
                                    {
                                        val ids = sortedFavs.map { it.id }
                                        onPlayVideoWithQueue(ids.first(), ids, strings.favoritesTab)
                                    }
                                } else null
                            )
                        }
                    }
                    if (sortedFavs.isEmpty()) {
                        item {
                            Text(
                                text = "No favorites yet",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                    } else {
                        val favIds = sortedFavs.map { it.id }
                        items(sortedFavs, key = { it.id }) { video ->
                            VideoListRowCard(
                                video = video,
                                onClick = { onPlayVideoWithQueue(video.id, favIds, strings.favoritesTab) },
                                onToggleFavorite = { onToggleFavorite(video) },
                                onMoreClick = { onPlayVideoWithQueue(video.id, favIds, strings.favoritesTab) }
                            )
                        }
                    }
                }
            }

            2 -> {
                // Offline & Real Device Storage (StatFs) + Sort/Isolate by Folder/Type
                val localVideos = remember(allVideos) { allVideos.filter { !it.isStream } }
                val localBytes = remember(localVideos) { localVideos.sumOf { it.sizeBytes } }
                val localFolders = remember(localVideos) { localVideos.map { it.folderName }.distinct().sorted() }
                val sortedLocalVideos = remember(localVideos, offSort, offType, offFolder) {
                    VideoSortFilterEngine.filterAndSort(
                        videos = localVideos,
                        folderIsolation = offFolder,
                        typeFilter = offType,
                        sortOption = offSort
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = strings.storageUsedLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                LinearProgressIndicator(
                                    progress = { storageTelemetry.usedFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = String.format(
                                            Locale.US,
                                            "%.1f GB / %.1f GB",
                                            storageTelemetry.usedGb,
                                            storageTelemetry.totalGb
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f GB Free", storageTelemetry.freeGb),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${localVideos.size} local videos • ${formatBytes(localBytes).ifEmpty { "Ready offline" }}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (localVideos.isNotEmpty()) {
                        item {
                            VideoSortFilterToolbar(
                                strings = strings,
                                sortOption = offSort,
                                onSelectSort = { offSort = it },
                                typeFilter = offType,
                                onSelectType = { offType = it },
                                availableFolders = localFolders,
                                selectedFolder = offFolder,
                                onSelectFolder = { offFolder = it },
                                onPlayAll = if (sortedLocalVideos.isNotEmpty()) {
                                    {
                                        val ids = sortedLocalVideos.map { it.id }
                                        onPlayVideoWithQueue(ids.first(), ids, offFolder ?: strings.offlineStorageTab)
                                    }
                                } else null
                            )
                        }
                    }

                    val localIds = sortedLocalVideos.map { it.id }
                    items(sortedLocalVideos, key = { "off_${it.id}" }) { vid ->
                        VideoListRowCard(
                            video = vid,
                            onClick = { onPlayVideoWithQueue(vid.id, localIds, offFolder ?: strings.offlineStorageTab) },
                            onToggleFavorite = { onToggleFavorite(vid) },
                            onMoreClick = { onPlayVideoWithQueue(vid.id, localIds, offFolder ?: strings.offlineStorageTab) }
                        )
                    }
                }
            }

            3 -> {
                val totalWatchedMs = remember(watchHistory) { watchHistory.sumOf { it.watchedDurationMs } }
                val moviesShare = remember(watchHistory) {
                    val total = watchHistory.size.coerceAtLeast(1)
                    (watchHistory.count { it.category.equals("Movies", true) } * 100) / total
                }
                val localShare = remember(watchHistory) {
                    val total = watchHistory.size.coerceAtLeast(1)
                    (watchHistory.count { it.category.equals("Local", true) } * 100) / total
                }

                val startOfToday = remember {
                    Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                }
                val todayHistory = remember(watchHistory, startOfToday) {
                    watchHistory.filter { it.watchedAt >= startOfToday }
                }
                val earlierHistory = remember(watchHistory, startOfToday) {
                    watchHistory.filter { it.watchedAt < startOfToday }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.weeklySummary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${strings.totalWatchTime}: ${formatDurationMs(totalWatchedMs)}",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .weight((moviesShare.coerceAtLeast(15)).toFloat())
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight((localShare.coerceAtLeast(15)).toFloat())
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.secondary)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(20f)
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.tertiary)
                                    )
                                }
                                Text(
                                    text = "${watchHistory.size} ${strings.watchedVideosCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (todayHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(todayHistory, key = { "today_${it.id}" }) { item ->
                            HistoryRowCard(
                                item = item,
                                matchedVideo = allVideos.find { it.id == item.videoId },
                                onClick = { onPlayVideo(item.videoId) }
                            )
                        }
                    }

                    if (earlierHistory.isNotEmpty()) {
                        item {
                            Text(
                                text = "Earlier",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(earlierHistory, key = { "old_${it.id}" }) { item ->
                            HistoryRowCard(
                                item = item,
                                matchedVideo = allVideos.find { it.id == item.videoId },
                                onClick = { onPlayVideo(item.videoId) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Playlist Detail & Add Videos Sheet with Sorting, Folder/Type Isolation & Full Library Search
    detailPlaylist?.let { pl ->
        var plQuery by remember(pl.id) { mutableStateOf("") }
        var plSort by remember(pl.id) { mutableStateOf(VideoSortOption.NEWEST) }
        var plType by remember(pl.id) { mutableStateOf(VideoTypeFilter.ALL) }
        var plFolder by remember(pl.id) { mutableStateOf<String?>(null) }

        val rawVidsInPlaylist = remember(playlistLinks, allVideos, pl.id) {
            playlistLinks.filter { it.playlistId == pl.id }.mapNotNull { link -> allVideos.find { it.id == link.videoId } }
        }
        val plFolders = remember(rawVidsInPlaylist, allVideos) {
            (rawVidsInPlaylist + allVideos).map { it.folderName }.filter { it.isNotBlank() }.distinct().sorted()
        }
        val vidsInPlaylist = remember(rawVidsInPlaylist, plQuery, plSort, plType, plFolder) {
            VideoSortFilterEngine.filterAndSort(
                videos = rawVidsInPlaylist,
                query = plQuery,
                folderIsolation = plFolder,
                typeFilter = plType,
                sortOption = plSort
            )
        }
        val availableToAdd = remember(allVideos, rawVidsInPlaylist, plQuery, plSort, plType, plFolder) {
            val existingIds = rawVidsInPlaylist.map { it.id }.toSet()
            val pool = allVideos.filter { it.id !in existingIds }
            VideoSortFilterEngine.filterAndSort(
                videos = pool,
                query = plQuery,
                folderIsolation = plFolder,
                typeFilter = plType,
                sortOption = plSort
            )
        }
        ModalBottomSheet(onDismissRequest = { detailPlaylist = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pl.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (pl.description.isNotBlank()) {
                            Text(pl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Button(
                        onClick = {
                            val ids = vidsInPlaylist.map { it.id }
                            detailPlaylist = null
                            ids.firstOrNull()?.let { onPlayVideoWithQueue(it, ids, pl.name) }
                        },
                        enabled = vidsInPlaylist.isNotEmpty()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.playAll)
                    }
                }

                OutlinedTextField(
                    value = plQuery,
                    onValueChange = { plQuery = it },
                    placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (plQuery.isNotEmpty()) {
                            IconButton(onClick = { plQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                VideoSortFilterToolbar(
                    strings = strings,
                    sortOption = plSort,
                    onSelectSort = { plSort = it },
                    typeFilter = plType,
                    onSelectType = { plType = it },
                    availableFolders = plFolders,
                    selectedFolder = plFolder,
                    onSelectFolder = { plFolder = it }
                )

                val plIds = vidsInPlaylist.map { it.id }
                LazyColumn(
                    modifier = Modifier.height(310.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vidsInPlaylist, key = { "plv_${it.id}" }) { vid ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            VideoListRowCard(
                                video = vid,
                                onClick = {
                                    detailPlaylist = null
                                    onPlayVideoWithQueue(vid.id, plIds, pl.name)
                                },
                                onToggleFavorite = { onToggleFavorite(vid) },
                                onMoreClick = { onRemoveVideoFromPlaylist(pl.id, vid.id) },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onRemoveVideoFromPlaylist(pl.id, vid.id) },
                                modifier = Modifier.testTag("remove_from_playlist_${vid.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = strings.removeFromPlaylist,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    if (availableToAdd.isNotEmpty()) {
                        item {
                            Text(
                                text = "+ Add from Library (${availableToAdd.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(availableToAdd, key = { "addpl_${it.id}" }) { vid ->
                            ListItem(
                                headlineContent = { Text(vid.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text("${vid.folderName} • ${formatDurationMs(vid.durationMs)}") },
                                trailingContent = {
                                    IconButton(onClick = { onAddVideoToPlaylist(pl.id, vid.id) }) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add to playlist")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text(strings.createPlaylist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePlaylist(name, desc)
                        showCreateDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(strings.cancel) }
            }
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        var desc by remember(target.id) { mutableStateOf(target.description) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text(strings.renamePlaylist) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenamePlaylist(target.id, name, desc)
                        renameTarget = null
                    },
                    enabled = name.isNotBlank()
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun HistoryRowCard(
    item: WatchHistoryEntity,
    matchedVideo: VideoEntity?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (matchedVideo != null) {
                VideoThumbnailBox(
                    video = matchedVideo,
                    showPlayIcon = false,
                    modifier = Modifier
                        .width(92.dp)
                        .height(54.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.videoTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Watched ${formatDurationMs(item.watchedDurationMs)} • ${item.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
        }
    }
}
