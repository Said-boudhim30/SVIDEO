package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.media.AudioManager
import android.net.Uri
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import com.example.data.db.ChapterEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.VideoNoteEntity
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.prefs.SvideoSettings
import com.example.hardware.NetworkTelemetry
import com.example.player.AudioFxState
import com.example.player.CastAndRouteHelper
import com.example.player.OutputRouteInfo
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.components.WavyVideoProgressBar
import com.example.ui.components.formatDurationMs
import com.example.ui.i18n.SvideoStrings
import com.example.ui.viewmodel.PlayerUiState
import com.example.ui.viewmodel.RepeatModeOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PlayerOrientationMode { AUTO, LANDSCAPE, PORTRAIT }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    strings: SvideoStrings,
    player: ExoPlayer,
    playerState: PlayerUiState,
    settings: SvideoSettings,
    prefs: AppPreferencesRepository,
    chapters: List<ChapterEntity>,
    notes: List<VideoNoteEntity>,
    audioFxState: AudioFxState,
    outputRoutes: List<OutputRouteInfo>,
    networkTelemetry: NetworkTelemetry,
    playlists: List<PlaylistEntity>,
    isInPipMode: Boolean,
    kidsTimeExpired: Boolean,
    onResetKidsTimer: () -> Unit,
    onPlayVideo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onToggleLoop: () -> Unit,
    onSetMaxQuality: (String, Int) -> Unit,
    onAttachSubtitleUri: (Uri) -> Unit,
    onAddChapter: (String) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onAudioSyncChange: (Long) -> Unit,
    onRefreshRoutes: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onEnterPip: () -> Unit,
    onOpenFullEqualizer: () -> Unit,
    onPersistProgress: () -> Unit,
    onSelectAudioTrack: (Int, Int) -> Unit = { _, _ -> },
    onSelectSubtitleTrack: (Int, Int) -> Unit = { _, _ -> },
    onDisableSubtitles: () -> Unit = {},
    onApplySubtitleDelay: (Long) -> Unit = {},
    onSetSleepTimer: (Int) -> Unit = {},
    onSetAbA: () -> Unit = {},
    onSetAbB: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    onToggleAudioOnly: () -> Unit = {},
    onCaptureFrame: () -> Unit = {},
    onClearStatusToast: () -> Unit = {},
    onLeavePlayer: () -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxStreamVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var isFullscreen by remember { mutableStateOf(false) }
    var orientationMode by remember { mutableStateOf(PlayerOrientationMode.AUTO) }
    var isLocked by remember { mutableStateOf(settings.kidLockDefault) }
    var controlsVisible by remember { mutableStateOf(true) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var showAddChapterDialog by remember { mutableStateOf(false) }

    var brightnessFeedback by remember { mutableStateOf<Int?>(null) }
    var volumeFeedback by remember { mutableStateOf<Int?>(null) }
    var horizontalSeekDeltaMs by remember { mutableStateOf<Long?>(null) }
    var horizontalSeekTargetMs by remember { mutableLongStateOf(0L) }
    var isHold2xActive by remember { mutableStateOf(false) }
    var currentBrightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.55f
        )
    }
    var currentVolumePct by remember {
        mutableIntStateOf(((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f) / maxStreamVol).roundToInt())
    }

    val isVerticalVideo = playerState.videoHeight > playerState.videoWidth && playerState.videoWidth > 0

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let(onAttachSubtitleUri)
    }

    // Keep screen on during playback & restore orientation on leave
    DisposableEffect(Unit) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            onLeavePlayer()
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(isFullscreen, orientationMode, isVerticalVideo) {
        activity?.requestedOrientation = when (orientationMode) {
            PlayerOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            PlayerOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            PlayerOrientationMode.AUTO -> when {
                isFullscreen && isVerticalVideo -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                isFullscreen -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    // Auto-hide gesture feedback, toast messages & HUD controls
    LaunchedEffect(playerState.statusMessage) {
        if (playerState.statusMessage != null) {
            delay(2400L)
            onClearStatusToast()
        }
    }
    LaunchedEffect(brightnessFeedback) {
        if (brightnessFeedback != null) {
            delay(1300L)
            brightnessFeedback = null
        }
    }
    LaunchedEffect(volumeFeedback) {
        if (volumeFeedback != null) {
            delay(1300L)
            volumeFeedback = null
        }
    }
    LaunchedEffect(controlsVisible, playerState.isPlaying) {
        if (controlsVisible && playerState.isPlaying && !isLocked && activeSheet == ActivePlayerSheet.NONE) {
            delay(4000L)
            controlsVisible = false
        }
    }

    BackHandler {
        if (isLocked) return@BackHandler
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onLeavePlayer()
            onBack()
        }
    }

    val subtitleColors = listOf(Color.White, Color(0xFFFFEB3B), Color(0xFFFFB300), Color(0xFF4DD0E1), Color(0xFF81C784))
    val subTextColor = subtitleColors.getOrElse(settings.subtitleColorIndex) { Color.White }.toArgb()
    val subBgColor = Color.Black.copy(alpha = settings.subtitleBgOpacity).toArgb()
    val subTypeface = when (settings.subtitleFontStyle) {
        "Serif" -> Typeface.SERIF
        "Mono" -> Typeface.MONOSPACE
        else -> Typeface.SANS_SERIF
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen || isInPipMode) Color.Black else MaterialTheme.colorScheme.background)
    ) {
        val isSplitLayout = !isFullscreen && !isInPipMode && maxWidth >= 720.dp

        val videoViewportContent: @Composable (Modifier) -> Unit = { viewportMod ->
            Box(
                modifier = viewportMod
                    .background(Color.Black)
                    .pointerInput(isLocked, settings.pinchToZoom) {
                        if (!isLocked && settings.pinchToZoom) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom > 1.15f) resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                else if (zoom < 0.88f) resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        }
                    }
                    .pointerInput(isLocked, settings.doubleTapSeekSeconds, playerState.playbackSpeed) {
                        detectTapGestures(
                            onPress = {
                                if (!isLocked) {
                                    val savedSpeed = playerState.playbackSpeed
                                    val holdJob = scope.launch {
                                        delay(380L)
                                        isHold2xActive = true
                                        onSetSpeed(2.0f)
                                    }
                                    tryAwaitRelease()
                                    holdJob.cancel()
                                    if (isHold2xActive) {
                                        isHold2xActive = false
                                        onSetSpeed(savedSpeed)
                                    }
                                }
                            },
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val deltaMs = settings.doubleTapSeekSeconds * 1000L
                                if (offset.x < size.width / 2f) {
                                    onSeekBy(-deltaMs)
                                } else {
                                    onSeekBy(deltaMs)
                                }
                            }
                        )
                    }
                .pointerInput(isLocked, settings.horizontalSwipeSeek, playerState.durationMs) {
                    if (isLocked || !settings.horizontalSwipeSeek) return@pointerInput
                    var accumDragX = 0f
                    var startPosMs = 0L
                    detectHorizontalDragGestures(
                        onDragStart = {
                            accumDragX = 0f
                            startPosMs = player.currentPosition.coerceAtLeast(0L)
                            horizontalSeekDeltaMs = 0L
                            horizontalSeekTargetMs = startPosMs
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            accumDragX += dragAmount
                            val frac = accumDragX / size.width.toFloat().coerceAtLeast(1f)
                            val dur = playerState.durationMs.coerceAtLeast(60_000L)
                            val span = dur.coerceAtMost(120_000L)
                            val delta = (frac * span).toLong()
                            horizontalSeekDeltaMs = delta
                            horizontalSeekTargetMs = (startPosMs + delta).coerceIn(0L, dur)
                        },
                        onDragEnd = {
                            if (abs(horizontalSeekDeltaMs ?: 0L) > 500L) {
                                onSeekTo(horizontalSeekTargetMs)
                            }
                            horizontalSeekDeltaMs = null
                        },
                        onDragCancel = {
                            horizontalSeekDeltaMs = null
                        }
                    )
                }
                .pointerInput(isLocked, settings.swipeForBrightness, settings.swipeForVolume) {
                    if (isLocked) return@pointerInput
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val deltaFrac = -dragAmount / size.height.toFloat()
                        if (change.position.x < size.width / 2f && settings.swipeForBrightness) {
                            currentBrightness = (currentBrightness + deltaFrac).coerceIn(0.05f, 1.0f)
                            activity?.window?.let { win ->
                                val lp = win.attributes
                                lp.screenBrightness = currentBrightness
                                win.attributes = lp
                            }
                            brightnessFeedback = (currentBrightness * 100).roundToInt()
                        } else if (change.position.x >= size.width / 2f && settings.swipeForVolume) {
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val step = if (deltaFrac > 0.025f) 1 else if (deltaFrac < -0.025f) -1 else 0
                            if (step != 0) {
                                val nextVol = (curVol + step).coerceIn(0, maxStreamVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                val pct = ((nextVol * 100f) / maxStreamVol).roundToInt()
                                currentVolumePct = pct
                                volumeFeedback = pct
                            } else {
                                val pct = ((curVol * 100f) / maxStreamVol).roundToInt()
                                currentVolumePct = pct
                                volumeFeedback = pct
                            }
                        }
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        keepScreenOn = true
                        this.player = player
                    }
                },
                update = { pv ->
                    if (pv.player !== player) pv.player = player
                    pv.resizeMode = resizeMode
                    pv.subtitleView?.let { sv ->
                        sv.visibility = if (settings.subtitlesEnabled) android.view.View.VISIBLE else android.view.View.GONE
                        sv.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, settings.subtitleFontSizeSp.toFloat())
                        sv.setStyle(
                            CaptionStyleCompat(
                                subTextColor,
                                subBgColor,
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.BLACK,
                                subTypeface
                            )
                        )
                        val lp = sv.layoutParams as? android.widget.FrameLayout.LayoutParams
                        if (lp != null) {
                            val targetGravity = if (settings.subtitlePosition == "Top") Gravity.TOP else Gravity.BOTTOM
                            if (lp.gravity != targetGravity) {
                                lp.gravity = targetGravity
                                sv.layoutParams = lp
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (playerState.audioOnlyMode && !isInPipMode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF151923), Color(0xFF0C0E14))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.Headphones,
                                    contentDescription = strings.audioOnlyMode,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Text(
                            text = playerState.currentVideo?.title ?: strings.audioOnlyMode,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        OutlinedButton(onClick = onToggleAudioOnly) {
                            Text("Resume Video", color = Color.White)
                        }
                    }
                }
            }

            if (playerState.isBuffering && !isInPipMode) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (isHold2xActive && !isInPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(strings.hold2xBadge, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Horizontal Swipe Seek Preview Pill
            horizontalSeekDeltaMs?.let { delta ->
                val sign = if (delta >= 0) "+" else "-"
                val sec = abs(delta / 1000L)
                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = "$sign${sec}s  •  ${formatDurationMs(horizontalSeekTargetMs)}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                    )
                }
            }

            // Brightness Gesture Pill
            brightnessFeedback?.let { pct ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Filled.BrightnessHigh, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("$pct%", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Volume Gesture Pill
            volumeFeedback?.let { pct ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("$pct%", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Kid Lock Overlay
            if (isLocked && !isInPipMode) {
                Surface(
                    color = Color.Black.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .clickable { isLocked = false }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.LockOpen, contentDescription = strings.tapToUnlock, tint = Color.White)
                        Text(strings.tapToUnlock, color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // HUD Overlay (hidden in PiP or when locked)
            if (!isInPipMode && !isLocked) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = controlsVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.58f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        // Top bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(onClick = {
                                    if (isFullscreen) {
                                        isFullscreen = false
                                    } else {
                                        onLeavePlayer()
                                        onBack()
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                                }
                                if (isFullscreen) {
                                    Text(
                                        text = playerState.currentVideo?.title ?: "",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = {
                                    onRefreshRoutes()
                                    activeSheet = ActivePlayerSheet.CAST_REMOTE
                                }) {
                                    Icon(Icons.Filled.Cast, contentDescription = strings.castTv, tint = Color.White)
                                }
                                IconButton(onClick = { activeSheet = ActivePlayerSheet.SUBTITLES }) {
                                    Icon(Icons.Filled.Subtitles, contentDescription = strings.subtitles, tint = Color.White)
                                }
                                IconButton(onClick = onEnterPip) {
                                    Icon(Icons.Filled.PictureInPictureAlt, contentDescription = strings.pipMode, tint = Color.White)
                                }
                                IconButton(onClick = { isLocked = true }) {
                                    Icon(Icons.Filled.Lock, contentDescription = strings.lockScreen, tint = Color.White)
                                }
                                IconButton(onClick = { activeSheet = ActivePlayerSheet.OPTIONS }) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Options", tint = Color.White)
                                }
                            }
                        }

                        // Fullscreen Vertical Brightness (Left) & Volume (Right) Pill Indicators (f0669934)
                        if (isFullscreen) {
                            VerticalEdgeMeter(
                                icon = Icons.Filled.BrightnessHigh,
                                fraction = currentBrightness,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 8.dp)
                            )
                            VerticalEdgeMeter(
                                icon = Icons.AutoMirrored.Filled.VolumeUp,
                                fraction = currentVolumePct / 100f,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 8.dp)
                            )
                        }

                        // Center Play/Seek Capsule Controls (matching d742934e & f0669934)
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isFullscreen) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.Black.copy(alpha = 0.5f),
                                    modifier = Modifier.clickable { activeSheet = ActivePlayerSheet.QUALITY_SPEED }
                                ) {
                                    Text(
                                        text = "${playerState.playbackSpeed}x",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onSeekBy(-settings.doubleTapSeekSeconds * 1000L) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            ) {
                                Icon(Icons.Filled.Replay10, contentDescription = "Rewind", tint = Color.White)
                            }

                            FilledIconButton(
                                onClick = onTogglePlayPause,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(62.dp)
                                    .testTag("player_play_pause_button")
                            ) {
                                Icon(
                                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            IconButton(
                                onClick = { onSeekBy(settings.doubleTapSeekSeconds * 1000L) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            ) {
                                Icon(Icons.Filled.Forward10, contentDescription = "Forward", tint = Color.White)
                            }

                            IconButton(
                                onClick = {
                                    resizeMode = when (resizeMode) {
                                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    }
                                },
                                modifier = Modifier
                                    .size(38.dp)
                                    .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            ) {
                                Icon(Icons.Filled.AspectRatio, contentDescription = "Aspect Ratio", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Bottom Scrubber, Active Chapter Floating Pill & Fullscreen button
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                        ) {
                            if (isFullscreen && chapters.isNotEmpty()) {
                                val currentCh = chapters.lastOrNull { it.positionMs <= playerState.positionMs }
                                    ?: chapters.firstOrNull()
                                currentCh?.let { ch ->
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.6f),
                                        modifier = Modifier
                                            .padding(bottom = 4.dp)
                                            .clickable {
                                                val idx = chapters.indexOf(ch)
                                                val next = chapters[(idx + 1) % chapters.size]
                                                onSeekTo(next.positionMs)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Filled.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                            Text(
                                                text = "${formatDurationMs(ch.positionMs)} • ${ch.title}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            val dur = playerState.durationMs.coerceAtLeast(1L)
                            val frac = (playerState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                            val chFracs = chapters.map { (it.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f) }
                            WavyVideoProgressBar(
                                progress = frac,
                                isPlaying = playerState.isPlaying,
                                wavyEnabled = settings.wavyProgressBar,
                                chapterFractions = chFracs,
                                onSeekFraction = { f -> onSeekTo((f * dur).toLong()) }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatDurationMs(playerState.positionMs)} / ${formatDurationMs(playerState.durationMs)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { activeSheet = ActivePlayerSheet.QUALITY_SPEED }) {
                                        Text("${playerState.playbackSpeed}x", color = Color.White)
                                    }
                                    IconButton(
                                        onClick = {
                                            orientationMode = when (orientationMode) {
                                                PlayerOrientationMode.AUTO -> {
                                                    isFullscreen = true
                                                    if (isVerticalVideo) PlayerOrientationMode.LANDSCAPE else PlayerOrientationMode.PORTRAIT
                                                }
                                                PlayerOrientationMode.LANDSCAPE -> {
                                                    isFullscreen = true
                                                    PlayerOrientationMode.PORTRAIT
                                                }
                                                PlayerOrientationMode.PORTRAIT -> {
                                                    isFullscreen = false
                                                    PlayerOrientationMode.AUTO
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("player_rotate_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.ScreenRotation,
                                            contentDescription = strings.rotateScreen,
                                            tint = if (orientationMode == PlayerOrientationMode.AUTO) Color.White else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = {
                                        isFullscreen = !isFullscreen
                                        if (!isFullscreen) orientationMode = PlayerOrientationMode.AUTO
                                    }) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Fullscreen",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        val infoColumnItems: LazyListScope.() -> Unit = {
            item {
                val video = playerState.currentVideo
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = video?.title ?: "Loading video...",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${video?.folderName ?: ""} • ${settings.decoderMode} • ${playerState.selectedQualityLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        playerState.sleepTimerRemainingSec?.let { rem ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiaryContainer
                            ) {
                                Text(
                                    text = "${rem / 60}:${(rem % 60).toString().padStart(2, '0')}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (playerState.abLoopStartMs != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.clickable { activeSheet = ActivePlayerSheet.AB_LOOP }
                            ) {
                                Text(
                                    text = if (playerState.abLoopEndMs != null) "A-B" else "A...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (!playerState.errorMessage.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = playerState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Action Pills (Audio, Share, Notes, Subtitles, Loop, Cast + Sleep Timer, A-B Loop, Audio-Only, Capture)
            item {
                val video = playerState.currentVideo
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(
                                onClick = { activeSheet = ActivePlayerSheet.AUDIO_EQ },
                                label = { Text(strings.audioAndEq) },
                                leadingIcon = { Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = {
                                    video?.let { v ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, v.title)
                                            putExtra(Intent.EXTRA_TEXT, "${v.title} — ${v.uriString}")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, strings.share))
                                    }
                                },
                                label = { Text(strings.share) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { activeSheet = ActivePlayerSheet.VIDEO_NOTES },
                                label = { Text("${strings.notesTitle} (${notes.size})") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.Comment, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { activeSheet = ActivePlayerSheet.SLEEP_TIMER },
                                label = { Text(strings.sleepTimer) },
                                leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            AssistChip(
                                onClick = { activeSheet = ActivePlayerSheet.SUBTITLES },
                                label = { Text(strings.subtitles) },
                                leadingIcon = { Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = { activeSheet = ActivePlayerSheet.AB_LOOP },
                                label = { Text(strings.abLoop) },
                                leadingIcon = { Icon(Icons.Filled.RepeatOne, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = onToggleAudioOnly,
                                label = { Text(strings.audioOnlyMode) },
                                leadingIcon = { Icon(Icons.Filled.Headphones, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = onCaptureFrame,
                                label = { Text(strings.captureFrame) },
                                leadingIcon = { Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = {
                                    orientationMode = when (orientationMode) {
                                        PlayerOrientationMode.AUTO -> {
                                            isFullscreen = true
                                            PlayerOrientationMode.LANDSCAPE
                                        }
                                        PlayerOrientationMode.LANDSCAPE -> {
                                            isFullscreen = true
                                            PlayerOrientationMode.PORTRAIT
                                        }
                                        PlayerOrientationMode.PORTRAIT -> {
                                            isFullscreen = false
                                            PlayerOrientationMode.AUTO
                                        }
                                    }
                                },
                                label = {
                                    Text(
                                        when (orientationMode) {
                                            PlayerOrientationMode.AUTO -> strings.orientationAuto
                                            PlayerOrientationMode.LANDSCAPE -> strings.orientationLandscape
                                            PlayerOrientationMode.PORTRAIT -> strings.orientationPortrait
                                        }
                                    )
                                },
                                leadingIcon = { Icon(Icons.Filled.ScreenRotation, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                        item {
                            val repeatLabel = when (playerState.repeatMode) {
                                RepeatModeOption.OFF -> strings.repeatOff
                                RepeatModeOption.ONE -> strings.repeatOne
                                RepeatModeOption.ALL -> strings.repeatAll
                            }
                            AssistChip(
                                onClick = onToggleLoop,
                                label = { Text(repeatLabel) },
                                leadingIcon = {
                                    Icon(
                                        if (playerState.repeatMode == RepeatModeOption.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                        item {
                            AssistChip(
                                onClick = {
                                    onRefreshRoutes()
                                    activeSheet = ActivePlayerSheet.CAST_REMOTE
                                },
                                label = { Text(strings.castTv) },
                                leadingIcon = { Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }
                    }
                }
            }

            // Chapters & Bookmarks Section with active card border & timestamp pill
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.chaptersTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { showAddChapterDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.addChapter)
                        }
                    }
                    if (chapters.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(chapters, key = { it.id }) { ch ->
                                val isActive = abs(playerState.positionMs - ch.positionMs) < 15_000L
                                Card(
                                    modifier = Modifier
                                        .width(164.dp)
                                        .clickable { onSeekTo(ch.positionMs) },
                                    shape = RoundedCornerShape(14.dp),
                                    border = if (isActive) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isActive) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text(
                                                text = formatDurationMs(ch.positionMs),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = ch.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Up Next Queue
            if (playerState.upNextQueue.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.upNext, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        playerState.activeQueueScopeLabel?.takeIf { it.isNotBlank() }?.let { scopeLbl ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = scopeLbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                items(playerState.upNextQueue.take(8), key = { "up_${it.id}" }) { nextVid ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPlayVideo(nextVid.id) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.DragHandle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            VideoThumbnailBox(
                                video = nextVid,
                                modifier = Modifier
                                    .width(92.dp)
                                    .height(54.dp),
                                showPlayIcon = false
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nextVid.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatDurationMs(nextVid.durationMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Filled.PlayArrow, contentDescription = "Play")
                        }
                    }
                }
            }
        }

        val miniTransportDock: @Composable () -> Unit = {
            Surface(
                tonalElevation = 4.dp,
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onSeekBy(-settings.doubleTapSeekSeconds * 1000L) }) {
                        Icon(Icons.Filled.Replay10, contentDescription = "Rewind")
                    }
                    FilledIconButton(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        modifier = Modifier.size(54.dp)
                    ) {
                        Icon(
                            imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Play/Pause",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = { onSeekBy(settings.doubleTapSeekSeconds * 1000L) }) {
                        Icon(Icons.Filled.Forward10, contentDescription = "Forward")
                    }
                    IconButton(onClick = {
                        playerState.upNextQueue.firstOrNull()?.let { onPlayVideo(it.id) }
                    }) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Next")
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.clickable { activeSheet = ActivePlayerSheet.QUALITY_SPEED }
                    ) {
                        Text(
                            text = "${playerState.playbackSpeed}x",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (isSplitLayout) {
            // Adaptive Tablet / Landscape Split Cinema Layout
            Row(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
                Column(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                    videoViewportContent(Modifier.weight(1f).fillMaxWidth())
                    miniTransportDock()
                }
                Surface(
                    modifier = Modifier.weight(0.42f).fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        content = infoColumnItems
                    )
                }
            }
        } else {
            // Portrait / Fullscreen / PiP Cinema Layout
            Column(modifier = Modifier.fillMaxSize()) {
                val viewportMod = when {
                    isFullscreen || isInPipMode -> Modifier.fillMaxSize()
                    isVerticalVideo -> Modifier.fillMaxWidth().statusBarsPadding().aspectRatio(4f / 3f)
                    else -> Modifier.fillMaxWidth().statusBarsPadding().aspectRatio(16f / 9f)
                }
                videoViewportContent(viewportMod)

                if (kidsTimeExpired && !isInPipMode) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Kids Screen Time Reached",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(onClick = onResetKidsTimer) { Text("Extend") }
                        }
                    }
                }

                if (!isFullscreen && !isInPipMode) {
                    Surface(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            content = infoColumnItems
                        )
                    }
                    miniTransportDock()
                }
            }
        }

        // Non-blocking floating status pill (e.g. screenshot saved, sleep timer done)
        playerState.statusMessage?.let { msg ->
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
            ) {
                Text(
                    text = msg,
                    color = MaterialTheme.colorScheme.inverseOnSurface,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }

    PlayerSheetHost(
        activeSheet = activeSheet,
        strings = strings,
        playerState = playerState,
        settings = settings,
        audioFxState = audioFxState,
        outputRoutes = outputRoutes,
        networkTelemetry = networkTelemetry,
        playlists = playlists,
        notes = notes,
        onDismiss = { activeSheet = ActivePlayerSheet.NONE },
        onShare = {
            playerState.currentVideo?.let { v ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, v.title)
                    putExtra(Intent.EXTRA_TEXT, "${v.title} — ${v.uriString}")
                }
                context.startActivity(Intent.createChooser(shareIntent, strings.share))
            }
        },
        onToggleLoop = onToggleLoop,
        onEnterPip = onEnterPip,
        onLockScreen = { isLocked = true },
        onSwitchSheet = { activeSheet = it },
        onOpenFullEqualizer = onOpenFullEqualizer,
        onSelectSpeed = onSetSpeed,
        onSelectQuality = onSetMaxQuality,
        onUpdateDataSaver = { ds, w4k ->
            scope.launch { prefs.updateStreamSettings(dataSaver = ds, wifiOnly4K = w4k) }
        },
        onPickSubtitleFile = { subtitlePickerLauncher.launch(arrayOf("*/*")) },
        onToggleSubtitles = { enabled ->
            scope.launch { prefs.updateSubtitleSettings(enabled = enabled) }
        },
        onSubtitleSizeChange = { sizeSp ->
            scope.launch { prefs.updateSubtitleSettings(fontSizeSp = sizeSp) }
        },
        onSubtitleStyleChange = { fontStyle, colorIdx, delayMs ->
            if (delayMs != null) {
                onApplySubtitleDelay(delayMs)
            }
            if (fontStyle != null || colorIdx != null) {
                scope.launch {
                    prefs.updateSubtitleSettings(
                        fontStyle = fontStyle,
                        colorIndex = colorIdx
                    )
                }
            }
        },
        onSelectAudioTrack = onSelectAudioTrack,
        onSelectSubtitleTrack = onSelectSubtitleTrack,
        onDisableSubtitles = onDisableSubtitles,
        onSetSleepTimer = onSetSleepTimer,
        onSetAbA = onSetAbA,
        onSetAbB = onSetAbB,
        onClearAbLoop = onClearAbLoop,
        onToggleAudioOnly = onToggleAudioOnly,
        onCaptureFrame = onCaptureFrame,
        onBassBoostChange = onBassBoostChange,
        onLoudnessChange = onLoudnessChange,
        onAudioSyncChange = onAudioSyncChange,
        onPlayPause = onTogglePlayPause,
        onSeekBy = onSeekBy,
        onSeekTo = onSeekTo,
        onPlayNext = {
            playerState.upNextQueue.firstOrNull()?.let { onPlayVideo(it.id) }
        },
        onOpenSystemCast = { CastAndRouteHelper.openSystemCastSettings(context) },
        onRefreshRoutes = onRefreshRoutes,
        onAddToPlaylist = onAddToPlaylist,
        onAddNote = onAddNote,
        onDeleteNote = onDeleteNote
    )

    if (showAddChapterDialog) {
        var chTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddChapterDialog = false },
            title = { Text("${strings.addChapter} (${formatDurationMs(playerState.positionMs)})") },
            text = {
                OutlinedTextField(
                    value = chTitle,
                    onValueChange = { chTitle = it },
                    label = { Text("Chapter Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onAddChapter(chTitle)
                    showAddChapterDialog = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showAddChapterDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun VerticalEdgeMeter(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    fraction: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color.Black.copy(alpha = 0.55f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(100.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = 0.25f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction.coerceIn(0.05f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
