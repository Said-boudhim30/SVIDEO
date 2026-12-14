package com.example.ui.screens

import android.app.Activity
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.FolderEntity
import com.example.data.db.VideoEntity
import com.example.security.IntegritySnapshot
import com.example.ui.components.VaultPinDialog
import com.example.ui.components.VideoListRowCard
import com.example.ui.components.VideoSortFilterEngine
import com.example.ui.components.VideoSortFilterToolbar
import com.example.ui.components.VideoSortOption
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.components.VideoTypeFilter
import com.example.ui.components.formatBytes
import com.example.ui.i18n.SvideoStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    strings: SvideoStrings,
    folders: List<FolderEntity>,
    allVideos: List<VideoEntity>,
    vaultVideos: List<VideoEntity>,
    vaultPinConfigured: Boolean,
    vaultUnlocked: Boolean,
    integritySnapshot: IntegritySnapshot,
    initialFolderName: String? = null,
    onConsumeInitialFolder: () -> Unit = {},
    onImportPickedVideos: (List<Uri>, String) -> Unit,
    onImportFolderTree: (Uri) -> Unit,
    onImportToVault: (List<Uri>) -> Unit,
    onSetupPin: (String) -> Boolean,
    onUnlockVault: (String) -> Boolean,
    onUnlockVaultByBiometric: () -> Boolean = { false },
    onRefreshFolders: () -> Unit = {},
    onLockVault: () -> Unit,
    onRemoveFromVault: (Long) -> Unit,
    onPlayVideo: (Long) -> Unit,
    onPlayVideoWithQueue: (Long, List<Long>, String?) -> Unit = { id, _, _ -> onPlayVideo(id) },
    onToggleFavorite: (VideoEntity) -> Unit,
    onDeleteFolder: (Long) -> Unit
) {
    val context = LocalContext.current
    var isGridView by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Device, 2=Streams, 3=Vault
    var sortMode by remember { mutableIntStateOf(0) } // 0=Recent, 1=Name, 2=Size
    var showSortMenu by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showImportSheet by remember { mutableStateOf(false) }
    var activeFolderModal by remember { mutableStateOf<FolderEntity?>(null) }
    var targetFolderNameForImport by remember { mutableStateOf("Auto") }

    LaunchedEffect(initialFolderName, folders) {
        if (!initialFolderName.isNullOrBlank()) {
            val match = folders.firstOrNull { it.name.equals(initialFolderName, ignoreCase = true) }
            if (match != null) {
                activeFolderModal = match
            }
            onConsumeInitialFolder()
        }
    }

    // Enforce FLAG_SECURE while Private Safe Vault is unlocked to block screenshots/recording
    DisposableEffect(vaultUnlocked) {
        val window = (context as? Activity)?.window
        if (vaultUnlocked) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    val openFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickedVideos(uris, targetFolderNameForImport)
            targetFolderNameForImport = "Auto"
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(40)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onImportPickedVideos(uris, targetFolderNameForImport)
            targetFolderNameForImport = "Auto"
        }
    }

    val folderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let(onImportFolderTree) }

    val vaultPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(15)
    ) { uris ->
        if (uris.isNotEmpty()) onImportToVault(uris)
    }

    val filteredFolders = remember(folders, selectedFilter, searchQuery, sortMode) {
        val base = folders.filter { f ->
            val matchesFilter = when (selectedFilter) {
                1 -> f.sourceType != "Streams"
                2 -> f.sourceType == "Streams"
                else -> true
            }
            val matchesQuery = searchQuery.isBlank() || f.name.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        when (sortMode) {
            1 -> base.sortedBy { it.name.lowercase() }
            2 -> base.sortedByDescending { it.name.lowercase() }
            3 -> base.sortedByDescending { it.videoCount }
            4 -> base.sortedByDescending { it.totalSizeBytes }
            5 -> base.sortedWith(compareBy<FolderEntity> { it.sourceType }.thenBy { it.name.lowercase() })
            else -> base.sortedByDescending { it.addedAt }
        }
    }

    val totalSize = remember(allVideos) { allVideos.sumOf { it.sizeBytes } }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    targetFolderNameForImport = "Auto"
                    showImportSheet = true
                },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(strings.addFolder) },
                modifier = Modifier.testTag("add_folder_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.navFolders,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val sz = formatBytes(totalSize).ifEmpty { "Local & Streams" }
                        Text(
                            text = "${folders.size} • ${allVideos.size} videos • $sz",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onRefreshFolders,
                            modifier = Modifier.testTag("refresh_folders_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = strings.refreshFolders)
                        }
                        Box {
                            IconButton(onClick = { showSortMenu = true }) {
                                Icon(Icons.Filled.Sort, contentDescription = "Sort Folders")
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(strings.sortNewest) },
                                    onClick = { sortMode = 0; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortNameAz) },
                                    onClick = { sortMode = 1; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortNameZa) },
                                    onClick = { sortMode = 2; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text("Most Videos") },
                                    onClick = { sortMode = 3; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortSize) },
                                    onClick = { sortMode = 4; showSortMenu = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(strings.sortTypeFormat) },
                                    onClick = { sortMode = 5; showSortMenu = false }
                                )
                            }
                        }

                        SingleChoiceSegmentedButtonRow {
                            SegmentedButton(
                                selected = isGridView,
                                onClick = { isGridView = true },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                icon = { Icon(Icons.Filled.GridView, contentDescription = "Grid", modifier = Modifier.size(16.dp)) },
                                label = {}
                            )
                            SegmentedButton(
                                selected = !isGridView,
                                onClick = { isGridView = false },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                icon = { Icon(Icons.Filled.ViewList, contentDescription = "List", modifier = Modifier.size(16.dp)) },
                                label = {}
                            )
                        }
                    }
                }
            }

            // Search folders input
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                val filterLabels = listOf(strings.allChip, strings.localChip, strings.streamsChip, strings.privateSafe)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filterLabels.size) { idx ->
                        FilterChip(
                            selected = selectedFilter == idx,
                            onClick = { selectedFilter = idx },
                            label = { Text(filterLabels[idx]) }
                        )
                    }
                }
            }

            // Private Safe Encrypted Vault Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!vaultUnlocked) {
                                pinError = null
                                showPinDialog = true
                            }
                        }
                        .testTag("private_safe_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (vaultUnlocked) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        }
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (vaultUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = strings.privateSafe,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${strings.pinProtected} • ${vaultVideos.size} items",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (vaultUnlocked) {
                                OutlinedButton(onClick = onLockVault) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lock")
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val canUseBiometric = remember(context, vaultPinConfigured, integritySnapshot.vaultPermitted) {
                                        if (!vaultPinConfigured || !integritySnapshot.vaultPermitted || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                                            false
                                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                            val bm = context.getSystemService(BiometricManager::class.java)
                                            @Suppress("DEPRECATION")
                                            bm?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
                                        } else {
                                            true
                                        }
                                    }
                                    if (canUseBiometric) {
                                        IconButton(
                                            onClick = {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                                    val prompt = BiometricPrompt.Builder(context)
                                                        .setTitle(strings.privateSafe)
                                                        .setSubtitle(strings.biometricUnlock)
                                                        .setNegativeButton(strings.cancel, context.mainExecutor) { _, _ -> }
                                                        .build()
                                                    prompt.authenticate(
                                                        CancellationSignal(),
                                                        context.mainExecutor,
                                                        object : BiometricPrompt.AuthenticationCallback() {
                                                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                                                                onUnlockVaultByBiometric()
                                                            }
                                                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                                                                pinError = null
                                                                showPinDialog = true
                                                            }
                                                        }
                                                    )
                                                }
                                            },
                                            modifier = Modifier.testTag("biometric_unlock_button")
                                        ) {
                                            Icon(
                                                Icons.Filled.Fingerprint,
                                                contentDescription = strings.biometricUnlock,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            pinError = null
                                            showPinDialog = true
                                        },
                                        modifier = Modifier.testTag("unlock_vault_button")
                                    ) {
                                        Text(strings.unlockAction)
                                    }
                                }
                            }
                        }

                        if (!integritySnapshot.vaultPermitted) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Vault sealed by runtime integrity shield",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        if (vaultUnlocked) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        vaultPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.pickVideos)
                                }
                            }
                        }
                    }
                }
            }

            if (vaultUnlocked && vaultVideos.isNotEmpty()) {
                items(vaultVideos, key = { "vault_${it.id}" }) { vid ->
                    VideoListRowCard(
                        video = vid,
                        onClick = { onPlayVideo(vid.id) },
                        onToggleFavorite = { onToggleFavorite(vid) },
                        onMoreClick = { onRemoveFromVault(vid.id) }
                    )
                }
            }

            if (selectedFilter != 3) {
                if (isGridView) {
                    val rows = filteredFolders.chunked(2)
                    items(rows) { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { folder ->
                                val folderVideos = remember(allVideos, folder.name) {
                                    allVideos.filter { it.folderName.equals(folder.name, ignoreCase = true) }
                                }
                                FolderGridCard(
                                    folder = folder,
                                    previewVideos = folderVideos.take(2),
                                    onClick = { activeFolderModal = folder },
                                    onDelete = { onDeleteFolder(folder.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else {
                    items(filteredFolders, key = { it.id }) { folder ->
                        val folderVideos = remember(allVideos, folder.name) {
                            allVideos.filter { it.folderName.equals(folder.name, ignoreCase = true) }
                        }
                        FolderGridCard(
                            folder = folder,
                            previewVideos = folderVideos.take(2),
                            onClick = { activeFolderModal = folder },
                            onDelete = { onDeleteFolder(folder.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    // Smart Folder Import Modal Sheet (Fixes Android "Create New Folder" trap)
    if (showImportSheet) {
        ModalBottomSheet(onDismissRequest = { showImportSheet = false }) {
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
                    supportingContent = { Text("Pick videos directly from Downloads, Movies, DCIM, WhatsApp...") },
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
                            showImportSheet = false
                            openFilesLauncher.launch(arrayOf("video/*"))
                        }
                )
                ListItem(
                    headlineContent = { Text(strings.browseGallery, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Albums organized by Camera, Downloads, Screenshots") },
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
                            showImportSheet = false
                            galleryPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        }
                )
                ListItem(
                    headlineContent = { Text(strings.linkSubfolderTree, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("Custom user folder or external USB/SD root") },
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
                            showImportSheet = false
                            folderLauncher.launch(null)
                        }
                )
            }
        }
    }

    // Interactive Folder Browser Sheet with Search, Sorting, Type Filtering & Scoped Queue
    activeFolderModal?.let { folder ->
        var folderQuery by remember(folder.id) { mutableStateOf("") }
        var folderSort by remember(folder.id) { mutableStateOf(VideoSortOption.NEWEST) }
        var folderTypeFilter by remember(folder.id) { mutableStateOf(VideoTypeFilter.ALL) }

        val rawFolderVideos = remember(allVideos, folder.name) {
            allVideos.filter { it.folderName.equals(folder.name, ignoreCase = true) }
        }
        val videosInFolder = remember(rawFolderVideos, folderQuery, folderSort, folderTypeFilter) {
            VideoSortFilterEngine.filterAndSort(
                videos = rawFolderVideos,
                query = folderQuery,
                typeFilter = folderTypeFilter,
                sortOption = folderSort
            )
        }
        ModalBottomSheet(onDismissRequest = { activeFolderModal = null }) {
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
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${videosInFolder.size} / ${rawFolderVideos.size} videos • ${formatBytes(videosInFolder.sumOf { it.sizeBytes })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            targetFolderNameForImport = folder.name
                            openFilesLauncher.launch(arrayOf("video/*"))
                        }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.pickVideos)
                    }
                }

                if (rawFolderVideos.isNotEmpty()) {
                    OutlinedTextField(
                        value = folderQuery,
                        onValueChange = { folderQuery = it },
                        placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (folderQuery.isNotEmpty()) {
                                IconButton(onClick = { folderQuery = "" }) {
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
                        sortOption = folderSort,
                        onSelectSort = { folderSort = it },
                        typeFilter = folderTypeFilter,
                        onSelectType = { folderTypeFilter = it },
                        onPlayAll = if (videosInFolder.isNotEmpty()) {
                            {
                                val ids = videosInFolder.map { it.id }
                                activeFolderModal = null
                                onPlayVideoWithQueue(ids.first(), ids, folder.name)
                            }
                        } else null
                    )
                }

                if (videosInFolder.isEmpty()) {
                    Text(
                        text = strings.folderEmptyHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    val folderIds = videosInFolder.map { it.id }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(320.dp)
                    ) {
                        items(videosInFolder, key = { "fv_${it.id}" }) { vid ->
                            VideoListRowCard(
                                video = vid,
                                onClick = {
                                    activeFolderModal = null
                                    onPlayVideoWithQueue(vid.id, folderIds, folder.name)
                                },
                                onToggleFavorite = { onToggleFavorite(vid) },
                                onMoreClick = {
                                    activeFolderModal = null
                                    onPlayVideoWithQueue(vid.id, folderIds, folder.name)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        VaultPinDialog(
            isSettingNewPin = !vaultPinConfigured,
            title = if (vaultPinConfigured) strings.enterPinTitle else strings.setPinTitle,
            confirmText = if (vaultPinConfigured) strings.unlockAction else strings.save,
            cancelText = strings.cancel,
            errorText = pinError,
            onDismiss = { showPinDialog = false },
            onSubmitPin = { enteredPin ->
                val ok = if (vaultPinConfigured) {
                    onUnlockVault(enteredPin)
                } else {
                    onSetupPin(enteredPin)
                }
                if (ok) {
                    showPinDialog = false
                } else {
                    pinError = "Invalid PIN or integrity check failed"
                }
            }
        )
    }
}

@Composable
private fun FolderGridCard(
    folder: FolderEntity,
    previewVideos: List<VideoEntity>,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("folder_card_${folder.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (folder.sourceType == "Streams") Icons.Filled.Public else Icons.Filled.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    if (previewVideos.isNotEmpty()) {
                        VideoThumbnailBox(
                            video = previewVideos.first(),
                            showPlayIcon = false,
                            modifier = Modifier
                                .width(54.dp)
                                .height(42.dp)
                        )
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove folder",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val sz = formatBytes(folder.totalSizeBytes)
            Text(
                text = buildString {
                    append("${folder.videoCount} videos")
                    if (sz.isNotEmpty()) append(" • $sz")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
