package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Rational
import androidx.lifecycle.Lifecycle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.i18n.stringsFor
import com.example.ui.navigation.SvideoRoute
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.HardwareLabScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KidsSpaceScreen
import com.example.ui.screens.PlaybackSettingsScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.PlaylistsAndHistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SubtitleSettingsScreen
import com.example.ui.theme.SvideoTheme
import com.example.ui.viewmodel.MainViewModel
import com.example.widget.SvideoWidgetContract

private data class WidgetNavCommand(
    val dest: String,
    val videoId: Long,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var isInPipMode by mutableStateOf(false)
    private var lastExitedPipElapsedMs: Long = 0L
    private var pendingExternalUri by mutableStateOf<Uri?>(null)
    private var pendingWidgetNav by mutableStateOf<WidgetNavCommand?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val strings = stringsFor(settings.language)

            SvideoTheme(
                palette = settings.themePalette,
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColorEnabled,
                contrastLevel = settings.contrastLevel,
                styleTone = settings.styleTone,
                language = settings.language
            ) {
                SvideoRootApp(
                    viewModel = viewModel,
                    widthSizeClass = widthSizeClass,
                    strings = strings,
                    isInPipMode = isInPipMode,
                    pendingExternalUri = pendingExternalUri,
                    onConsumeExternalUri = { pendingExternalUri = null },
                    pendingWidgetNav = pendingWidgetNav,
                    onConsumeWidgetNav = { pendingWidgetNav = null },
                    onEnterPip = { enterPipSafely() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                if (uri != null) {
                    pendingExternalUri = uri
                }
            }
            Intent.ACTION_SEND -> {
                val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                if (uri != null) {
                    pendingExternalUri = uri
                }
            }
            SvideoWidgetContract.ACTION_WIDGET_OPEN -> {
                val dest = intent.getStringExtra(SvideoWidgetContract.EXTRA_WIDGET_DEST)
                    ?: SvideoWidgetContract.DEST_HOME
                val videoId = intent.getLongExtra(SvideoWidgetContract.EXTRA_WIDGET_VIDEO_ID, -1L)
                pendingWidgetNav = WidgetNavCommand(dest = dest, videoId = videoId)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lastExitedPipElapsedMs = 0L
        viewModel.refreshIntegrityAndHardware()
    }

    override fun onStop() {
        super.onStop()
        val exitedPipJustNow = lastExitedPipElapsedMs > 0L &&
            (SystemClock.elapsedRealtime() - lastExitedPipElapsedMs) < 1500L
        if (exitedPipJustNow) {
            lastExitedPipElapsedMs = 0L
            shutdownPlaybackAndTask()
            return
        }
        val settings = viewModel.settings.value
        val pState = viewModel.playerState.value
        if (!isInPipMode && !isChangingConfigurations && !settings.backgroundPlayback && !pState.audioOnlyMode) {
            viewModel.onLeavePlayer()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val pState = viewModel.playerState.value
        if (viewModel.settings.value.pipAutoEnter && pState.isPlaying && pState.currentVideo != null) {
            enterPipSafely()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        val wasInPip = isInPipMode
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        if (wasInPip && !isInPictureInPictureMode) {
            // If Activity is already STOPPED (CREATED), user tapped X to close PiP window
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                shutdownPlaybackAndTask()
            } else {
                // On Android 12+, onPictureInPictureModeChanged(false) can precede onStop() when closing PiP
                lastExitedPipElapsedMs = SystemClock.elapsedRealtime()
            }
        }
    }

    private fun shutdownPlaybackAndTask() {
        viewModel.stopPlaybackAndBackgroundService()
        try {
            finishAndRemoveTask()
        } catch (_: Throwable) {
            finish()
        }
    }

    private fun enterPipSafely() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        try {
            val pState = viewModel.playerState.value
            val w = pState.videoWidth.takeIf { it > 0 } ?: 16
            val h = pState.videoHeight.takeIf { it > 0 } ?: 9
            val rawRatio = w.toFloat() / h.toFloat()
            val safeRatio = when {
                rawRatio > 2.35f -> Rational(235, 100)
                rawRatio < (1f / 2.35f) -> Rational(100, 235)
                else -> Rational(w, h)
            }
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(safeRatio)
                .build()
            enterPictureInPictureMode(params)
        } catch (_: Throwable) {
        }
    }
}

@Composable
private fun SvideoRootApp(
    viewModel: MainViewModel,
    widthSizeClass: WindowWidthSizeClass,
    strings: com.example.ui.i18n.SvideoStrings,
    isInPipMode: Boolean,
    pendingExternalUri: Uri?,
    onConsumeExternalUri: () -> Unit,
    pendingWidgetNav: WidgetNavCommand?,
    onConsumeWidgetNav: () -> Unit,
    onEnterPip: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val publicVideos by viewModel.publicVideos.collectAsStateWithLifecycle()
    val vaultVideos by viewModel.vaultVideos.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val kidsVideos by viewModel.kidsVideos.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistLinks by viewModel.playlistLinks.collectAsStateWithLifecycle()
    val watchHistory by viewModel.watchHistory.collectAsStateWithLifecycle()
    val hardwareReport by viewModel.hardwareReport.collectAsStateWithLifecycle()
    val networkTelemetry by viewModel.networkTelemetry.collectAsStateWithLifecycle()
    val storageTelemetry by viewModel.storageTelemetry.collectAsStateWithLifecycle()
    val benchmarkResult by viewModel.benchmarkResult.collectAsStateWithLifecycle()
    val isBenchmarking by viewModel.isBenchmarking.collectAsStateWithLifecycle()
    val integritySnapshot by viewModel.integritySnapshot.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val chapters by viewModel.currentChapters.collectAsStateWithLifecycle()
    val notes by viewModel.currentNotes.collectAsStateWithLifecycle()
    val audioFxState by viewModel.audioFx.state.collectAsStateWithLifecycle()
    val vaultUnlocked by viewModel.vaultUnlocked.collectAsStateWithLifecycle()
    val outputRoutes by viewModel.outputRoutes.collectAsStateWithLifecycle()
    val kidsTimerRemainingSec by viewModel.kidsTimerRemainingSec.collectAsStateWithLifecycle()
    val kidsTimeExpired by viewModel.kidsTimeExpired.collectAsStateWithLifecycle()

    val appContext = androidx.compose.ui.platform.LocalContext.current
    var pendingFolderFilter by remember { mutableStateOf<String?>(null) }
    var askedNotifPerm by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(currentDest, settings.backgroundPlayback) {
        if (currentDest?.hasRoute<SvideoRoute.Playlists>() == true ||
            currentDest?.hasRoute<SvideoRoute.Player>() == true
        ) {
            viewModel.refreshNetworkAndStorage()
        }
        if (currentDest?.hasRoute<SvideoRoute.Equalizer>() == true ||
            currentDest?.hasRoute<SvideoRoute.Player>() == true
        ) {
            viewModel.refreshOutputRoutes()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotifPerm &&
            (currentDest?.hasRoute<SvideoRoute.Player>() == true || settings.backgroundPlayback)
        ) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotifPerm = true
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(pendingExternalUri) {
        pendingExternalUri?.let { uri ->
            viewModel.playExternalUri(uri)
            navController.navigate(SvideoRoute.Player(-1L))
            onConsumeExternalUri()
        }
    }

    LaunchedEffect(pendingWidgetNav) {
        pendingWidgetNav?.let { cmd ->
            when (cmd.dest) {
                SvideoWidgetContract.DEST_PLAYER -> {
                    if (cmd.videoId > 0L) {
                        viewModel.openAndPlayVideo(cmd.videoId)
                        navController.navigate(SvideoRoute.Player(cmd.videoId)) {
                            launchSingleTop = true
                        }
                    }
                }
                SvideoWidgetContract.DEST_FOLDERS,
                SvideoWidgetContract.DEST_VAULT -> {
                    navController.navigate(SvideoRoute.Folders) {
                        popUpTo(SvideoRoute.Home) { saveState = true }
                        launchSingleTop = true
                    }
                }
                SvideoWidgetContract.DEST_PLAYLISTS -> {
                    navController.navigate(SvideoRoute.Playlists) {
                        popUpTo(SvideoRoute.Home) { saveState = true }
                        launchSingleTop = true
                    }
                }
                SvideoWidgetContract.DEST_HARDWARE -> {
                    navController.navigate(SvideoRoute.HardwareLab) {
                        launchSingleTop = true
                    }
                }
                SvideoWidgetContract.DEST_KIDS -> {
                    navController.navigate(SvideoRoute.KidsSpace) {
                        launchSingleTop = true
                    }
                }
                else -> {
                    navController.navigate(SvideoRoute.Home) {
                        popUpTo(SvideoRoute.Home) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            onConsumeWidgetNav()
        }
    }

    val isTopLevelTab = currentDest?.let { dest ->
        dest.hasRoute<SvideoRoute.Home>() ||
            dest.hasRoute<SvideoRoute.Folders>() ||
            dest.hasRoute<SvideoRoute.Playlists>() ||
            dest.hasRoute<SvideoRoute.Settings>()
    } ?: true

    val isCompact = widthSizeClass == WindowWidthSizeClass.Compact

    val navItems = listOf(
        Triple(SvideoRoute.Home, strings.navHome, Pair(Icons.Filled.Home, Icons.Outlined.Home)),
        Triple(SvideoRoute.Folders, strings.navFolders, Pair(Icons.Filled.Folder, Icons.Outlined.Folder)),
        Triple(SvideoRoute.Playlists, strings.navPlaylists, Pair(Icons.Filled.PlaylistPlay, Icons.Outlined.PlaylistPlay)),
        Triple(SvideoRoute.Settings, strings.navSettings, Pair(Icons.Filled.Settings, Icons.Outlined.Settings))
    )

    val isPlayerRoute = currentDest?.hasRoute<SvideoRoute.Player>() == true

    Scaffold(
        contentWindowInsets = if (isPlayerRoute) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (isCompact && isTopLevelTab && !isInPipMode) {
                NavigationBar {
                    navItems.forEach { (route, label, icons) ->
                        val selected = currentDest?.hasRoute(route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(SvideoRoute.Home) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) icons.first else icons.second,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isCompact && isTopLevelTab && !isInPipMode) {
                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                    navItems.forEach { (route, label, icons) ->
                        val selected = currentDest?.hasRoute(route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(route) {
                                    popUpTo(SvideoRoute.Home) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) icons.first else icons.second,
                                    contentDescription = label
                                )
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val containerModifier = if (isPlayerRoute || isInPipMode) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier.widthIn(max = 920.dp).fillMaxSize()
                }

                Box(modifier = containerModifier) {
                    NavHost(
                        navController = navController,
                        startDestination = SvideoRoute.Home,
                        enterTransition = { fadeIn(animationSpec = tween(140)) },
                        exitTransition = { fadeOut(animationSpec = tween(140)) },
                        popEnterTransition = { fadeIn(animationSpec = tween(140)) },
                        popExitTransition = { fadeOut(animationSpec = tween(140)) }
                    ) {
                        composable<SvideoRoute.Home> {
                            HomeScreen(
                                strings = strings,
                                videos = publicVideos,
                                continueWatching = continueWatching,
                                folders = folders,
                                hardwareReport = hardwareReport,
                                integritySnapshot = integritySnapshot,
                                onboardingCompleted = settings.onboardingCompleted,
                                onDismissOnboarding = { viewModel.dismissOnboarding() },
                                onImportM3uUri = { uri ->
                                    viewModel.importM3uPlaylist(uri) { firstId ->
                                        viewModel.openAndPlayVideo(firstId)
                                        navController.navigate(SvideoRoute.Player(firstId))
                                    }
                                },
                                onPlayVideo = { id ->
                                    viewModel.openAndPlayVideo(id)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onPlayVideoWithQueue = { id, queueIds, scopeLabel ->
                                    viewModel.openAndPlayVideo(id, queueIds, scopeLabel)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onImportPickedUris = { uris ->
                                    viewModel.importLocalVideos(uris) { firstId ->
                                        viewModel.openAndPlayVideo(firstId)
                                        navController.navigate(SvideoRoute.Player(firstId))
                                    }
                                },
                                onImportFolderTree = { viewModel.importFolderTree(it) },
                                onAddStreamUrl = { url, title ->
                                    viewModel.addStreamUrl(url, title) { id ->
                                        viewModel.openAndPlayVideo(id)
                                        navController.navigate(SvideoRoute.Player(id))
                                    }
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onMoveToVault = { viewModel.moveVideoToVault(it, true) },
                                onDeleteVideo = { viewModel.deleteVideo(it) },
                                onOpenHardwareLab = { navController.navigate(SvideoRoute.HardwareLab) },
                                onOpenFolderTab = { folderName ->
                                    pendingFolderFilter = folderName
                                    navController.navigate(SvideoRoute.Folders) {
                                        popUpTo(SvideoRoute.Home) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }

                        composable<SvideoRoute.Folders> {
                            FoldersScreen(
                                strings = strings,
                                folders = folders,
                                allVideos = publicVideos,
                                vaultVideos = vaultVideos,
                                vaultPinConfigured = settings.vaultPinHash.isNotBlank(),
                                vaultUnlocked = vaultUnlocked,
                                integritySnapshot = integritySnapshot,
                                initialFolderName = pendingFolderFilter,
                                onConsumeInitialFolder = { pendingFolderFilter = null },
                                onImportPickedVideos = { uris, folder ->
                                    viewModel.importLocalVideos(uris, folderName = folder)
                                },
                                onImportFolderTree = { viewModel.importFolderTree(it) },
                                onImportToVault = { uris -> viewModel.importLocalVideos(uris, inVault = true) },
                                onSetupPin = { viewModel.setupVaultPin(it) },
                                onUnlockVault = { viewModel.unlockVault(it) },
                                onUnlockVaultByBiometric = { viewModel.unlockVaultByBiometric() },
                                onRefreshFolders = { viewModel.refreshLinkedFolders() },
                                onLockVault = { viewModel.lockVault() },
                                onRemoveFromVault = { viewModel.moveVideoToVault(it, false) },
                                onPlayVideo = { id ->
                                    viewModel.openAndPlayVideo(id)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onPlayVideoWithQueue = { id, queueIds, scopeLabel ->
                                    viewModel.openAndPlayVideo(id, queueIds, scopeLabel)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onDeleteFolder = { viewModel.deleteFolder(it) }
                            )
                        }

                        composable<SvideoRoute.Playlists> {
                            PlaylistsAndHistoryScreen(
                                strings = strings,
                                playlists = playlists,
                                playlistLinks = playlistLinks,
                                allVideos = publicVideos,
                                favorites = favorites,
                                watchHistory = watchHistory,
                                storageTelemetry = storageTelemetry,
                                onCreatePlaylist = { n, d -> viewModel.createPlaylist(n, d) },
                                onRenamePlaylist = { id, n, d -> viewModel.renamePlaylist(id, n, d) },
                                onDeletePlaylist = { viewModel.deletePlaylist(it) },
                                onAddVideoToPlaylist = { pid, vid -> viewModel.addVideoToPlaylist(pid, vid) },
                                onRemoveVideoFromPlaylist = { pid, vid -> viewModel.removeVideoFromPlaylist(pid, vid) },
                                onPlayVideo = { id ->
                                    viewModel.openAndPlayVideo(id)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onPlayVideoWithQueue = { id, queueIds, scopeLabel ->
                                    viewModel.openAndPlayVideo(id, queueIds, scopeLabel)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onClearHistory = { viewModel.clearWatchHistory() }
                            )
                        }

                        composable<SvideoRoute.Settings> {
                            SettingsScreen(
                                strings = strings,
                                settings = settings,
                                hardwareReport = hardwareReport,
                                integritySnapshot = integritySnapshot,
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onOpenHardwareLab = { navController.navigate(SvideoRoute.HardwareLab) },
                                onOpenPlaybackSettings = { navController.navigate(SvideoRoute.PlaybackSettings) },
                                onOpenEqualizer = { navController.navigate(SvideoRoute.Equalizer) },
                                onOpenSubtitleSettings = { navController.navigate(SvideoRoute.SubtitleSettings) },
                                onOpenAppearance = { navController.navigate(SvideoRoute.Appearance) },
                                onOpenKidsSpace = { navController.navigate(SvideoRoute.KidsSpace) }
                            )
                        }

                        composable<SvideoRoute.Player> { entry ->
                            val route = entry.toRoute<SvideoRoute.Player>()
                            LaunchedEffect(route.videoId) {
                                if (route.videoId > 0L && playerState.currentVideo?.id != route.videoId) {
                                    viewModel.openAndPlayVideo(route.videoId)
                                }
                            }
                            PlayerScreen(
                                strings = strings,
                                player = viewModel.getOrCreatePlayer(),
                                playerState = playerState,
                                settings = settings,
                                prefs = viewModel.prefs,
                                chapters = chapters,
                                notes = notes,
                                audioFxState = audioFxState,
                                outputRoutes = outputRoutes,
                                networkTelemetry = networkTelemetry,
                                playlists = playlists,
                                isInPipMode = isInPipMode,
                                kidsTimeExpired = kidsTimeExpired,
                                onResetKidsTimer = { viewModel.resetKidsTimer() },
                                onPlayVideo = { id -> viewModel.openAndPlayVideo(id) },
                                onTogglePlayPause = { viewModel.togglePlayPause() },
                                onSeekTo = { viewModel.seekTo(it) },
                                onSeekBy = { viewModel.seekBy(it) },
                                onSetSpeed = { viewModel.setPlaybackSpeed(it) },
                                onToggleLoop = { viewModel.toggleLoop() },
                                onSetMaxQuality = { lbl, br -> viewModel.setMaxQualityConstraint(lbl, br) },
                                onAttachSubtitleUri = { viewModel.attachExternalSubtitle(it) },
                                onAddChapter = { viewModel.addChapterAtCurrentPosition(it) },
                                onBassBoostChange = { viewModel.setBassBoost(it) },
                                onLoudnessChange = { viewModel.setLoudnessGain(it) },
                                onAudioSyncChange = { viewModel.setAudioSyncDelay(it) },
                                onRefreshRoutes = { viewModel.refreshOutputRoutes() },
                                onAddToPlaylist = { pid ->
                                    playerState.currentVideo?.id?.let { vid ->
                                        viewModel.addVideoToPlaylist(pid, vid)
                                    }
                                },
                                onAddNote = { viewModel.addVideoNote(it) },
                                onDeleteNote = { viewModel.deleteVideoNote(it) },
                                onEnterPip = onEnterPip,
                                onOpenFullEqualizer = { navController.navigate(SvideoRoute.Equalizer) },
                                onPersistProgress = { viewModel.persistCurrentPlaybackProgress() },
                                onSelectAudioTrack = { g, t -> viewModel.selectAudioTrack(g, t) },
                                onSelectSubtitleTrack = { g, t -> viewModel.selectSubtitleTrack(g, t) },
                                onDisableSubtitles = { viewModel.disableEmbeddedSubtitles() },
                                onApplySubtitleDelay = { ms -> viewModel.applySubtitleDelayAndReload(ms) },
                                onSetSleepTimer = { mins -> viewModel.setSleepTimerMinutes(mins) },
                                onSetAbA = { viewModel.setAbPointA() },
                                onSetAbB = { viewModel.setAbPointB() },
                                onClearAbLoop = { viewModel.clearAbLoop() },
                                onToggleAudioOnly = { viewModel.toggleAudioOnlyMode() },
                                onCaptureFrame = { viewModel.captureCurrentFrame() },
                                onClearStatusToast = { viewModel.clearStatusToast() },
                                onLeavePlayer = { viewModel.onLeavePlayer() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SvideoRoute.HardwareLab> {
                            HardwareLabScreen(
                                strings = strings,
                                report = hardwareReport,
                                benchmarkResult = benchmarkResult,
                                isBenchmarking = isBenchmarking,
                                onRunBenchmark = { viewModel.runHardwareBenchmark() },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SvideoRoute.PlaybackSettings> {
                            PlaybackSettingsScreen(
                                strings = strings,
                                settings = settings,
                                prefs = viewModel.prefs,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SvideoRoute.Equalizer> {
                            val selectedRouteName = outputRoutes.firstOrNull { it.isActive }?.name ?: "Built-in Speaker / Active Route"
                            EqualizerScreen(
                                strings = strings,
                                audioFxState = audioFxState,
                                audioSyncDelayMs = settings.audioSyncDelayMs,
                                activeDeviceName = selectedRouteName,
                                onToggleEnabled = { viewModel.setEqEnabled(it) },
                                onBandLevelChange = { idx, lvl -> viewModel.setEqBandLevel(idx, lvl) },
                                onApplyPreset = { viewModel.applyEqPreset(it) },
                                onBassBoostChange = { viewModel.setBassBoost(it) },
                                onLoudnessChange = { viewModel.setLoudnessGain(it) },
                                onAudioSyncChange = { viewModel.setAudioSyncDelay(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SvideoRoute.SubtitleSettings> {
                            SubtitleSettingsScreen(
                                strings = strings,
                                settings = settings,
                                prefs = viewModel.prefs,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SvideoRoute.Appearance> {
                            AppearanceScreen(
                                strings = strings,
                                settings = settings,
                                onSelectPalette = { viewModel.setThemePalette(it) },
                                onSelectMode = { viewModel.setThemeMode(it) },
                                onToggleDynamicColor = { viewModel.setDynamicColor(it) },
                                onContrastChange = { viewModel.setContrastLevel(it) },
                                onSelectStyleTone = { viewModel.setStyleTone(it) },
                                onToggleWavyProgress = { viewModel.setWavyProgress(it) },
                                onTogglePlayerTint = { viewModel.setPlayerTint(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SvideoRoute.KidsSpace> {
                            KidsSpaceScreen(
                                strings = strings,
                                settings = settings,
                                prefs = viewModel.prefs,
                                kidsVideos = kidsVideos,
                                timerRemainingSec = kidsTimerRemainingSec,
                                timerExpired = kidsTimeExpired,
                                onResetTimer = { viewModel.resetKidsTimer() },
                                onPlayVideo = { id ->
                                    viewModel.openAndPlayVideo(id)
                                    navController.navigate(SvideoRoute.Player(id))
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}

private object ScaffoldDefaults {
    val contentWindowInsets: WindowInsets
        @Composable get() = androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
}
