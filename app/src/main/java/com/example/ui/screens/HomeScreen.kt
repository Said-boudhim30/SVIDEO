package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.FolderEntity
import com.example.data.db.VideoEntity
import com.example.hardware.DeviceHardwareReport
import com.example.player.CastAndRouteHelper
import com.example.security.IntegritySnapshot
import com.example.ui.components.AddStreamUrlDialog
import com.example.ui.components.TierBadgePill
import com.example.ui.components.VideoListRowCard
import com.example.ui.components.VideoSortFilterEngine
import com.example.ui.components.VideoSortFilterToolbar
import com.example.ui.components.VideoSortOption
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.components.VideoTypeFilter
import com.example.ui.components.formatDurationMs
import com.example.ui.i18n.SvideoStrings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    strings: SvideoStrings,
    videos: List<VideoEntity>,
    continueWatching: List<VideoEntity>,
    folders: List<FolderEntity>,
    hardwareReport: DeviceHardwareReport,
    integritySnapshot: IntegritySnapshot,
    onboardingCompleted: Boolean = true,
    onDismissOnboarding: () -> Unit = {},
    onImportM3uUri: (Uri) -> Unit = {},
    onPlayVideo: (Long) -> Unit,
    onPlayVideoWithQueue: (Long, List<Long>, String?) -> Unit = { id, _, _ -> onPlayVideo(id) },
    onImportPickedUris: (List<Uri>) -> Unit,
    onImportFolderTree: (Uri) -> Unit,
    onAddStreamUrl: (String, String) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onMoveToVault: (Long) -> Unit,
    onDeleteVideo: (Long) -> Unit,
    onOpenHardwareLab: () -> Unit,
    onOpenFolderTab: (String?) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableIntStateOf(0) }
    var sortOption by remember { mutableStateOf(VideoSortOption.NEWEST) }
    var typeFilter by remember { mutableStateOf(VideoTypeFilter.ALL) }
    var isolatedFolder by remember { mutableStateOf<String?>(null) }
    var groupByFolder by remember { mutableStateOf(false) }
    var showAddStreamDialog by remember { mutableStateOf(false) }
    var showImportSourceSheet by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showOwnerDialog by remember { mutableStateOf(false) }
    var optionsTarget by remember { mutableStateOf<VideoEntity?>(null) }

    // Android Photo Picker (Zero-permission gallery albums)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(30)
    ) { uris ->
        if (uris.isNotEmpty()) onImportPickedUris(uris)
    }

    // SAF Document Picker (Directly opens existing phone folders like Downloads, Movies, DCIM without creating folders)
    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportPickedUris(uris)
    }

    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        treeUri?.let(onImportFolderTree)
    }

    val m3uPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onImportM3uUri)
    }

    // Real Android Speech Recognition intent
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                searchQuery = spoken
                showVoiceSheet = false
            }
        }
    }

    val availableFolderNames = remember(videos, folders) {
        (folders.map { it.name } + videos.map { it.folderName }).filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredVideos = remember(videos, searchQuery, selectedFilter, sortOption, typeFilter, isolatedFolder) {
        val categoryFiltered = videos.filter { v ->
            when (selectedFilter) {
                1 -> v.category.equals("Movies", ignoreCase = true)
                2 -> !v.isStream
                3 -> v.isStream
                4 -> v.isFavorite
                5 -> v.isKidFriendly
                else -> true
            }
        }
        VideoSortFilterEngine.filterAndSort(
            videos = categoryFiltered,
            query = searchQuery,
            folderIsolation = isolatedFolder,
            typeFilter = typeFilter,
            sortOption = sortOption
        )
    }

    val groupedByFolder = remember(filteredVideos, groupByFolder, sortOption) {
        if (groupByFolder || sortOption == VideoSortOption.FOLDER) {
            VideoSortFilterEngine.groupByFolder(filteredVideos)
        } else {
            emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Streamlined Brand Header + Hardware Tier + Owner Pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "SVIDEO",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = strings.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SAID BOUDHIM • v1.3",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TierBadgePill(
                        tier = hardwareReport.tier,
                        modifier = Modifier
                            .clickable(onClick = onOpenHardwareLab)
                            .testTag("home_hardware_badge")
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .size(38.dp)
                            .clickable { showOwnerDialog = true }
                            .testTag("owner_profile_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "SB",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        // First-Launch Welcome & Guided Setup Card
        if (!onboardingCompleted) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.onboardingTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            IconButton(
                                onClick = onDismissOnboarding,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Clear,
                                    contentDescription = strings.close,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = strings.onboardingSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    openDocumentLauncher.launch(arrayOf("video/*"))
                                    onDismissOnboarding()
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.browsePhoneFolders, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    videoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                    onDismissOnboarding()
                                }
                            ) {
                                Text(strings.browseGallery, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        TextButton(
                            onClick = onDismissOnboarding,
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("onboarding_get_started")
                        ) {
                            Text(strings.getStarted)
                        }
                    }
                }
            }
        }

        // Pill Search Bar + Animated Voice Modal Trigger
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = strings.searchPlaceholder,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear")
                            }
                        }
                        IconButton(
                            onClick = { showVoiceSheet = true },
                            modifier = Modifier.testTag("voice_search_button")
                        ) {
                            Icon(
                                Icons.Filled.Mic,
                                contentDescription = "Voice Search",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(28.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input")
            )
        }

        // Quick Action Import Strip — Zero-trap phone folders + Gallery Albums + Stream URL
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilledTonalButton(
                        onClick = { openDocumentLauncher.launch(arrayOf("video/*")) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("open_document_video_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.browsePhoneFolders)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_local_video_button")
                    ) {
                        Icon(Icons.Filled.PermMedia, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.browseGallery)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = { showImportSourceSheet = true },
                        modifier = Modifier.testTag("home_add_folder_button")
                    ) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addFolder)
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = { showAddStreamDialog = true },
                        modifier = Modifier.testTag("home_add_stream_button")
                    ) {
                        Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addStreamUrl)
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            val chips = listOf(
                strings.allChip,
                strings.moviesChip,
                strings.localChip,
                strings.streamsChip,
                strings.favoritesChip,
                strings.kidsChip
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(chips.size) { index ->
                    FilterChip(
                        selected = selectedFilter == index,
                        onClick = { selectedFilter = index },
                        label = { Text(chips[index]) }
                    )
                }
            }
        }

        // Sort, Type & Folder Isolation Toolbar
        item {
            VideoSortFilterToolbar(
                strings = strings,
                sortOption = sortOption,
                onSelectSort = { sortOption = it },
                typeFilter = typeFilter,
                onSelectType = { typeFilter = it },
                availableFolders = availableFolderNames,
                selectedFolder = isolatedFolder,
                onSelectFolder = { isolatedFolder = it },
                groupByFolder = groupByFolder,
                onToggleGroupByFolder = { groupByFolder = it },
                onPlayAll = if (filteredVideos.isNotEmpty()) {
                    {
                        val ids = filteredVideos.map { it.id }
                        onPlayVideoWithQueue(ids.first(), ids, isolatedFolder ?: strings.recentVideos)
                    }
                } else null
            )
        }

        // Continue Watching Carousel (with thumbnail bottom progress bar & play badge)
        if (continueWatching.isNotEmpty() && searchQuery.isBlank() && selectedFilter == 0) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.continueWatching,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(continueWatching, key = { "cw_${it.id}" }) { video ->
                            Card(
                                modifier = Modifier
                                    .width(220.dp)
                                    .clickable { onPlayVideo(video.id) },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            ) {
                                Column {
                                    Box(modifier = Modifier.fillMaxWidth().height(124.dp)) {
                                        VideoThumbnailBox(
                                            video = video,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (video.durationMs > 0) {
                                            LinearProgressIndicator(
                                                progress = {
                                                    (video.lastPositionMs.toFloat() / video.durationMs.toFloat())
                                                        .coerceIn(0f, 1f)
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.BottomCenter)
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = video.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val rem = (video.durationMs - video.lastPositionMs).coerceAtLeast(0L)
                                        Text(
                                            text = "${strings.remainingLabel} ${formatDurationMs(rem)} • ${video.folderName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Folders 2x2 Grid Preview (clickable directly into specific folder)
        if (folders.isNotEmpty() && searchQuery.isBlank() && selectedFilter == 0) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.myFolders,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onOpenFolderTab(null) }) {
                                Text(strings.allChip)
                            }
                            IconButton(onClick = onOpenHardwareLab) {
                                Icon(Icons.Filled.Memory, contentDescription = strings.hardwareLabTitle)
                            }
                        }
                    }
                    val previewFolders = folders.take(4).chunked(2)
                    previewFolders.forEach { rowFolders ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowFolders.forEach { folder ->
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onOpenFolderTab(folder.name) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (folder.sourceType == "Streams") Icons.Filled.Public else Icons.Filled.Folder,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${folder.videoCount} videos",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                            if (rowFolders.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Recent Videos Section
        item {
            Text(
                text = strings.recentVideos,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        if (filteredVideos.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VideoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(42.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = strings.emptyVideosHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showImportSourceSheet = true }) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.browsePhoneFolders)
                        }
                    }
                }
            }
        } else if (groupedByFolder.isNotEmpty()) {
            groupedByFolder.forEach { (folderTitle, folderList) ->
                item(key = "grp_hdr_$folderTitle") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "$folderTitle (${folderList.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = {
                                    val ids = folderList.map { it.id }
                                    onPlayVideoWithQueue(ids.first(), ids, folderTitle)
                                }
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.playAll)
                            }
                        }
                    }
                }
                items(folderList, key = { "grp_${folderTitle}_${it.id}" }) { video ->
                    VideoListRowCard(
                        video = video,
                        onClick = {
                            onPlayVideoWithQueue(video.id, folderList.map { it.id }, folderTitle)
                        },
                        onToggleFavorite = { onToggleFavorite(video) },
                        onMoreClick = { optionsTarget = video },
                        modifier = Modifier.testTag("video_card_${video.id}")
                    )
                }
            }
        } else {
            val filteredIds = filteredVideos.map { it.id }
            items(filteredVideos, key = { it.id }) { video ->
                VideoListRowCard(
                    video = video,
                    onClick = { onPlayVideoWithQueue(video.id, filteredIds, isolatedFolder ?: strings.recentVideos) },
                    onToggleFavorite = { onToggleFavorite(video) },
                    onMoreClick = { optionsTarget = video },
                    modifier = Modifier.testTag("video_card_${video.id}")
                )
            }
        }
    }

    // Smart Import Source Sheet (never forces folder creation)
    if (showImportSourceSheet) {
        ModalBottomSheet(onDismissRequest = { showImportSourceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.addFolder,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                ListItem(
                    headlineContent = { Text(strings.browsePhoneFolders, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Downloads, Movies, DCIM, WhatsApp Video...") },
                    leadingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showImportSourceSheet = false
                            openDocumentLauncher.launch(arrayOf("video/*"))
                        }
                )
                ListItem(
                    headlineContent = { Text(strings.browseGallery, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Camera, Albums, Reels & Recorded clips") },
                    leadingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PermMedia, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showImportSourceSheet = false
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                )
                ListItem(
                    headlineContent = { Text(strings.linkSubfolderTree, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Custom user-created folder or USB OTG drive") },
                    leadingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showImportSourceSheet = false
                            folderTreeLauncher.launch(null)
                        }
                )
                ListItem(
                    headlineContent = { Text(strings.importM3uPlaylist, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("IPTV / .m3u / .m3u8 live channel & VOD playlists") },
                    leadingContent = {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PlaylistPlay, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    },
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            showImportSourceSheet = false
                            m3uPickerLauncher.launch(
                                arrayOf(
                                    "audio/x-mpegurl",
                                    "application/vnd.apple.mpegurl",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        }
                )
            }
        }
    }

    // Animated Voice Search Modal Sheet (matching 5e122e6f mockup)
    if (showVoiceSheet) {
        val pulseTransition = rememberInfiniteTransition(label = "voicePulse")
        val pulseScale by pulseTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseScale"
        )
        ModalBottomSheet(onDismissRequest = { showVoiceSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = strings.voiceListening,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.voiceSpeakNow,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(120.dp)
                        .clickable {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceListening)
                            }
                            if (intent.resolveActivity(context.packageManager) != null) {
                                voiceLauncher.launch(intent)
                            }
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(62.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Start Voice Recognition",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // Quick filter pills derived from real library titles/folders
                val quickKeywords = remember(videos, folders) {
                    (folders.map { it.name } + videos.map { it.title }).distinct().take(4)
                }
                if (quickKeywords.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickKeywords.forEach { kw ->
                            AssistChip(
                                onClick = {
                                    searchQuery = kw
                                    showVoiceSheet = false
                                },
                                label = { Text(kw, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceListening)
                        }
                        if (intent.resolveActivity(context.packageManager) != null) {
                            voiceLauncher.launch(intent)
                        } else {
                            showVoiceSheet = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.voiceListening)
                }
            }
        }
    }

    // Owner & Shield Quick Info Dialog
    if (showOwnerDialog) {
        AlertDialog(
            onDismissRequest = { showOwnerDialog = false },
            icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text("SVIDEO v1.3") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${strings.ownerLabel}: SAID BOUDHIM", fontWeight = FontWeight.SemiBold)
                    Text("${strings.emailLabel}: saidboudhim0@gmail.com")
                    Text(
                        "${strings.shieldStatusLabel}: ${if (integritySnapshot.vaultPermitted) strings.shieldVerified else "Restricted"} (${integritySnapshot.trustScore}%)"
                    )
                    Text("${strings.deviceTierLabel}: ${hardwareReport.tier.name} (${hardwareReport.socOrHardware})")
                }
            },
            confirmButton = {
                Button(onClick = {
                    showOwnerDialog = false
                    onOpenHardwareLab()
                }) {
                    Text(strings.hardwareLabTitle)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOwnerDialog = false }) { Text(strings.close) }
            }
        )
    }

    if (showAddStreamDialog) {
        AddStreamUrlDialog(
            titleText = strings.addStreamUrl,
            confirmText = strings.confirm,
            cancelText = strings.cancel,
            onDismiss = { showAddStreamDialog = false },
            onConfirm = { url, title ->
                onAddStreamUrl(url, title)
                showAddStreamDialog = false
            }
        )
    }

    optionsTarget?.let { target ->
        ModalBottomSheet(onDismissRequest = { optionsTarget = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                ListItem(
                    headlineContent = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    supportingContent = { Text(target.folderName) }
                )
                ListItem(
                    headlineContent = { Text("Play Now") },
                    leadingContent = { Icon(Icons.Filled.PlayArrow, contentDescription = null) },
                    modifier = Modifier.clickable {
                        optionsTarget = null
                        onPlayVideo(target.id)
                    }
                )
                ListItem(
                    headlineContent = { Text(strings.privateSafe) },
                    leadingContent = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onMoveToVault(target.id)
                        optionsTarget = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Delete from library") },
                    leadingContent = { Icon(Icons.Filled.Clear, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onDeleteVideo(target.id)
                        optionsTarget = null
                    }
                )
            }
        }
    }
}
