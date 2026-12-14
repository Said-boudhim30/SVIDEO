package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.db.VideoEntity
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.prefs.SvideoSettings
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.ThemePalette
import com.example.player.AudioFxState
import com.example.ui.components.VideoListRowCard
import com.example.ui.components.WavyVideoProgressBar
import com.example.ui.i18n.SvideoStrings
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSettingsScreen(
    strings: SvideoStrings,
    settings: SvideoSettings,
    prefs: AppPreferencesRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var seekSecDraft by remember(settings.doubleTapSeekSeconds) {
        mutableFloatStateOf(settings.doubleTapSeekSeconds.toFloat())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.playbackSettingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Interactive Gesture Diagram Header (matching mockup)
            item {
                GestureDiagramHeroCard(
                    swipeBrightness = settings.swipeForBrightness,
                    swipeVolume = settings.swipeForVolume,
                    horizSeek = settings.horizontalSwipeSeek
                )
            }

            item {
                Text(strings.gesturesAndShortcuts, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            item {
                ToggleSettingCard("Swipe for Volume", "Right side vertical swipe (↑ / ↓)", settings.swipeForVolume) {
                    scope.launch { prefs.updateGestureSettings(swipeVolume = it) }
                }
            }
            item {
                ToggleSettingCard("Swipe for Brightness", "Left side vertical swipe (↑ / ↓)", settings.swipeForBrightness) {
                    scope.launch { prefs.updateGestureSettings(swipeBrightness = it) }
                }
            }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Double-Tap Seek Interval (${seekSecDraft.roundToInt()}s)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = seekSecDraft,
                            onValueChange = { seekSecDraft = it },
                            onValueChangeFinished = {
                                scope.launch { prefs.updateGestureSettings(doubleTapSec = seekSecDraft.roundToInt()) }
                            },
                            valueRange = 5f..30f,
                            steps = 4
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 30).forEach { sec ->
                                FilterChip(
                                    selected = seekSecDraft.roundToInt() == sec,
                                    onClick = {
                                        seekSecDraft = sec.toFloat()
                                        scope.launch { prefs.updateGestureSettings(doubleTapSec = sec) }
                                    },
                                    label = { Text("${sec}s") }
                                )
                            }
                        }
                    }
                }
            }
            item {
                ToggleSettingCard("Two-Finger Pinch to Zoom", "Fit / Fill / Zoom aspect ratio", settings.pinchToZoom) {
                    scope.launch { prefs.updateGestureSettings(pinchZoom = it) }
                }
            }
            item {
                ToggleSettingCard("Horizontal Swipe to Seek", "Scrub forward & backward anywhere on video", settings.horizontalSwipeSeek) {
                    scope.launch { prefs.updateGestureSettings(horizSeek = it) }
                }
            }
            item {
                ToggleSettingCard("Child Lock Default (Kid Lock)", "Lock screen controls automatically", settings.kidLockDefault) {
                    scope.launch { prefs.updateGestureSettings(kidLockDefault = it) }
                }
            }
            item {
                ToggleSettingCard("Shake Phone to Pause/Play", "Uses real hardware accelerometer", settings.shakeToPause) {
                    scope.launch { prefs.updateGestureSettings(shakeToPause = it) }
                }
            }
            item {
                ToggleSettingCard("Auto-Resume Videos", "Pick up where you left off", settings.autoResumeVideos) {
                    scope.launch { prefs.updateGestureSettings(autoResume = it) }
                }
            }
            item {
                ToggleSettingCard("Auto-Play Next Video", "Play next item in queue automatically", settings.autoPlayNext) {
                    scope.launch { prefs.updateGestureSettings(autoPlayNext = it) }
                }
            }
            item {
                ToggleSettingCard("Picture-in-Picture (PiP)", "Auto-enter floating window on home swipe", settings.pipAutoEnter) {
                    scope.launch { prefs.updateGestureSettings(pipAuto = it) }
                }
            }
            item {
                ToggleSettingCard(
                    title = strings.backgroundPlayTitle,
                    subtitle = "Keep audio playing with Media3 lockscreen notification when leaving player",
                    checked = settings.backgroundPlayback,
                    onCheckedChange = { scope.launch { prefs.updateGestureSettings(backgroundPlay = it) } }
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Hardware Acceleration Decoder", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val modes = listOf("HW", "HW+", "SW")
                            modes.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = settings.decoderMode == mode,
                                    onClick = { scope.launch { prefs.updateGestureSettings(decoderMode = mode) } },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size)
                                ) {
                                    Text(mode)
                                }
                            }
                        }
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = {
                        seekSecDraft = 10f
                        scope.launch {
                            prefs.updateGestureSettings(
                                swipeVolume = true,
                                swipeBrightness = true,
                                doubleTapSec = 10,
                                pinchZoom = true,
                                horizSeek = true,
                                kidLockDefault = false,
                                shakeToPause = false,
                                autoResume = true,
                                autoPlayNext = true,
                                pipAuto = true,
                                decoderMode = "HW"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Gestures & Decoder Defaults")
                }
            }
        }
    }
}

@Composable
private fun GestureDiagramHeroCard(
    swipeBrightness: Boolean,
    swipeVolume: Boolean,
    horizSeek: Boolean
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Miniature phone outline illustrating Left Brightness & Right Volume swipe zones
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF141824),
                border = androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .width(196.dp)
                    .height(126.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.ArrowUpward,
                            contentDescription = null,
                            tint = if (swipeBrightness) Color(0xFFFFD54F) else Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFFFD54F).copy(alpha = if (swipeBrightness) 0.25f else 0.08f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Filled.BrightnessHigh,
                                    contentDescription = null,
                                    tint = if (swipeBrightness) Color(0xFFFFD54F) else Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Icon(
                            Icons.Filled.ArrowDownward,
                            contentDescription = null,
                            tint = if (swipeBrightness) Color(0xFFFFD54F) else Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (horizSeek) "← Scrub →" else "Locked",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Filled.ArrowUpward,
                            contentDescription = null,
                            tint = if (swipeVolume) Color(0xFF80DEEA) else Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF80DEEA).copy(alpha = if (swipeVolume) 0.25f else 0.08f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = null,
                                    tint = if (swipeVolume) Color(0xFF80DEEA) else Color.Gray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Icon(
                            Icons.Filled.ArrowDownward,
                            contentDescription = null,
                            tint = if (swipeVolume) Color(0xFF80DEEA) else Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(
                text = "Volume ↑↓ (Right)  •  Brightness ↑↓ (Left)  •  Seek ←→",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
    strings: SvideoStrings,
    audioFxState: AudioFxState,
    audioSyncDelayMs: Long = 0L,
    activeDeviceName: String = "Active Audio Session",
    onToggleEnabled: (Boolean) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onApplyPreset: (Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onAudioSyncChange: (Long) -> Unit = {},
    onBack: () -> Unit
) {
    // Local slider caches prevent DataStore write lag during continuous dragging
    val bandDrafts = remember { mutableStateMapOf<Int, Float>() }
    LaunchedEffect(audioFxState.bands, audioFxState.selectedPresetIndex) {
        audioFxState.bands.forEach { bandDrafts[it.index] = it.levelMb.toFloat() }
    }
    var bassDraft by remember(audioFxState.bassBoostStrength) {
        mutableFloatStateOf(audioFxState.bassBoostStrength.toFloat())
    }
    var loudnessDraft by remember(audioFxState.loudnessGainMb) {
        mutableFloatStateOf(audioFxState.loudnessGainMb.toFloat())
    }
    var syncDraft by remember(audioSyncDelayMs) {
        mutableFloatStateOf(audioSyncDelayMs.toFloat())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.equalizerTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Output Device Pill
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Headphones, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeDeviceName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (audioFxState.isHardwareSupported) "Media3 Hardware AudioEffect DSP Active" else "Play any video to attach live hardware DSP",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            item {
                ToggleSettingCard(
                    title = "Master Audio Equalizer",
                    subtitle = if (audioFxState.isHardwareSupported) "Connected to active Media3 DSP session" else "Start playing a video to bind live audio session",
                    checked = audioFxState.isEnabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            if (audioFxState.presets.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(audioFxState.presets.size) { idx ->
                            FilterChip(
                                selected = audioFxState.selectedPresetIndex == idx,
                                onClick = { onApplyPreset(idx) },
                                label = { Text(audioFxState.presets[idx]) }
                            )
                        }
                    }
                }
            }

            // Custom Canvas Frequency Curve & Band Visualizer Card (matching EQ mockup)
            item {
                val primaryColor = MaterialTheme.colorScheme.primary
                val secondaryColor = MaterialTheme.colorScheme.tertiary
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                val displayBands = if (audioFxState.bands.isNotEmpty()) {
                    audioFxState.bands.map { (bandDrafts[it.index] ?: it.levelMb.toFloat()) }
                } else {
                    listOf(250f, 100f, -150f, 300f, 450f)
                }
                val labels = if (audioFxState.bands.isNotEmpty()) {
                    audioFxState.bands.map { it.label }
                } else {
                    listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")
                }
                val minRange = audioFxState.minLevelMb.toFloat().takeIf { it < 0f } ?: -1500f
                val maxRange = audioFxState.maxLevelMb.toFloat().takeIf { it > 0f } ?: 1500f

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = primaryColor)
                            Text("Frequency Response Curve", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(145.dp)
                                .pointerInput(audioFxState.bands, audioFxState.isEnabled, minRange, maxRange) {
                                    if (!audioFxState.isEnabled || audioFxState.bands.isEmpty()) return@pointerInput
                                    fun updateBandAt(offset: Offset, commit: Boolean) {
                                        val count = audioFxState.bands.size.coerceAtLeast(1)
                                        val colW = size.width.toFloat() / count
                                        val bandPos = (offset.x / colW).toInt().coerceIn(0, count - 1)
                                        val topPad = 16.dp.toPx()
                                        val bottomPad = 16.dp.toPx()
                                        val usableH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
                                        val norm = (1f - (offset.y - topPad) / usableH).coerceIn(0f, 1f)
                                        val targetLevel = minRange + norm * (maxRange - minRange)
                                        val bandIdx = audioFxState.bands[bandPos].index
                                        bandDrafts[bandIdx] = targetLevel
                                        if (commit) {
                                            onBandLevelChange(bandIdx, targetLevel.roundToInt())
                                        }
                                    }
                                    detectTapGestures { offset ->
                                        updateBandAt(offset, commit = true)
                                    }
                                }
                                .pointerInput(audioFxState.bands, audioFxState.isEnabled, minRange, maxRange) {
                                    if (!audioFxState.isEnabled || audioFxState.bands.isEmpty()) return@pointerInput
                                    var activeBandIdx = -1
                                    detectVerticalDragGestures(
                                        onDragStart = { start ->
                                            val count = audioFxState.bands.size.coerceAtLeast(1)
                                            val colW = size.width.toFloat() / count
                                            val bandPos = (start.x / colW).toInt().coerceIn(0, count - 1)
                                            activeBandIdx = audioFxState.bands[bandPos].index
                                        },
                                        onVerticalDrag = { change, _ ->
                                            change.consume()
                                            if (activeBandIdx >= 0) {
                                                val topPad = 16.dp.toPx()
                                                val bottomPad = 16.dp.toPx()
                                                val usableH = (size.height - topPad - bottomPad).coerceAtLeast(10f)
                                                val norm = (1f - (change.position.y - topPad) / usableH).coerceIn(0f, 1f)
                                                val targetLevel = minRange + norm * (maxRange - minRange)
                                                bandDrafts[activeBandIdx] = targetLevel
                                            }
                                        },
                                        onDragEnd = {
                                            if (activeBandIdx >= 0) {
                                                val finalLevel = bandDrafts[activeBandIdx]?.roundToInt() ?: 0
                                                onBandLevelChange(activeBandIdx, finalLevel)
                                                activeBandIdx = -1
                                            }
                                        },
                                        onDragCancel = { activeBandIdx = -1 }
                                    )
                                }
                        ) {
                            val count = displayBands.size.coerceAtLeast(2)
                            val colWidth = size.width / count
                            val span = (maxRange - minRange).coerceAtLeast(1f)
                            val topPad = 16.dp.toPx()
                            val bottomPad = 16.dp.toPx()
                            val usableH = (size.height - topPad - bottomPad).coerceAtLeast(10f)

                            // Zero dB midline
                            val midY = topPad + usableH / 2f
                            drawLine(
                                color = trackColor,
                                start = Offset(0f, midY),
                                end = Offset(size.width, midY),
                                strokeWidth = 1.5.dp.toPx()
                            )

                            val points = mutableListOf<Offset>()
                            displayBands.forEachIndexed { i, value ->
                                val norm = ((value - minRange) / span).coerceIn(0f, 1f)
                                val cx = colWidth * i + colWidth / 2f
                                val cy = topPad + (1f - norm) * usableH
                                points.add(Offset(cx, cy))

                                // Vertical slider track
                                val barW = 10.dp.toPx()
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(cx - barW / 2f, topPad),
                                    size = Size(barW, usableH),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                                // Filled level from bottom up to point
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(primaryColor, secondaryColor)),
                                    topLeft = Offset(cx - barW / 2f, cy),
                                    size = Size(barW, (topPad + usableH - cy).coerceAtLeast(barW)),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }

                            // Smooth Bezier curve connecting EQ nodes
                            if (points.size >= 2) {
                                val curvePath = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    for (i in 0 until points.size - 1) {
                                        val p0 = points[i]
                                        val p1 = points[i + 1]
                                        val midX = (p0.x + p1.x) / 2f
                                        cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                                    }
                                }
                                drawPath(
                                    path = curvePath,
                                    color = primaryColor,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            points.forEach { pt ->
                                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = pt)
                                drawCircle(color = primaryColor, radius = 4.dp.toPx(), center = pt)
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            labels.forEach { lbl ->
                                Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Graphic Equalizer Bands", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (audioFxState.bands.isEmpty()) {
                            Text(
                                text = "Play any video first so Android attaches the hardware AudioEffect session to ExoPlayer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            audioFxState.bands.forEach { band ->
                                val draftVal = bandDrafts[band.index] ?: band.levelMb.toFloat()
                                val db = draftVal / 100f
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(band.label, style = MaterialTheme.typography.labelMedium)
                                        Text("${if (db >= 0) "+" else ""}${db.roundToInt()} dB", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Slider(
                                        value = draftVal,
                                        onValueChange = { bandDrafts[band.index] = it },
                                        onValueChangeFinished = {
                                            onBandLevelChange(band.index, (bandDrafts[band.index] ?: band.levelMb.toFloat()).roundToInt())
                                        },
                                        valueRange = audioFxState.minLevelMb.toFloat()..audioFxState.maxLevelMb.toFloat(),
                                        enabled = audioFxState.isEnabled
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Bass Boost (${(bassDraft / 10f).roundToInt()}%)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = bassDraft,
                            onValueChange = { bassDraft = it },
                            onValueChangeFinished = { onBassBoostChange(bassDraft.roundToInt()) },
                            valueRange = 0f..1000f,
                            enabled = audioFxState.isEnabled && audioFxState.bassBoostSupported
                        )

                        Text("Dialogue Loudness Enhancer (+${(loudnessDraft / 100f).roundToInt()} dB)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = loudnessDraft,
                            onValueChange = { loudnessDraft = it },
                            onValueChangeFinished = { onLoudnessChange(loudnessDraft.roundToInt()) },
                            valueRange = 0f..1500f,
                            enabled = audioFxState.isEnabled && audioFxState.loudnessSupported
                        )

                        Text("${strings.audioSyncLabel}: ${syncDraft.roundToInt()} ms", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = syncDraft,
                            onValueChange = { syncDraft = it },
                            onValueChangeFinished = { onAudioSyncChange(syncDraft.roundToInt().toLong()) },
                            valueRange = -1000f..1000f
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubtitleSettingsScreen(
    strings: SvideoStrings,
    settings: SvideoSettings,
    prefs: AppPreferencesRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val colors = listOf(Color.White, Color(0xFFFFEB3B), Color(0xFFFFB300), Color(0xFF4DD0E1), Color(0xFF81C784))
    val previewColor = colors.getOrElse(settings.subtitleColorIndex) { Color.White }

    var fontSizeDraft by remember(settings.subtitleFontSizeSp) { mutableFloatStateOf(settings.subtitleFontSizeSp.toFloat()) }
    var bgOpacityDraft by remember(settings.subtitleBgOpacity) { mutableFloatStateOf(settings.subtitleBgOpacity) }
    var subDelayDraft by remember(settings.subtitleDelayMs) { mutableFloatStateOf(settings.subtitleDelayMs.toFloat()) }

    val previewFontFamily = when (settings.subtitleFontStyle) {
        "Serif" -> FontFamily.Serif
        "Mono" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.subtitleSettingsTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_cinema_hero),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (settings.subtitlesEnabled) {
                        Surface(
                            color = Color.Black.copy(alpha = bgOpacityDraft),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .align(if (settings.subtitlePosition == "Top") Alignment.TopCenter else Alignment.BottomCenter)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "SVIDEO Live Subtitle Preview • ترجمة تجريبية",
                                color = previewColor,
                                fontSize = fontSizeDraft.roundToInt().sp,
                                fontFamily = previewFontFamily,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            item {
                ToggleSettingCard("Enable Subtitles", "Show embedded or external .SRT/.VTT captions", settings.subtitlesEnabled) {
                    scope.launch { prefs.updateSubtitleSettings(enabled = it) }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Text Size: ${fontSizeDraft.roundToInt()}sp", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = fontSizeDraft,
                            onValueChange = { fontSizeDraft = it },
                            onValueChangeFinished = {
                                scope.launch { prefs.updateSubtitleSettings(fontSizeSp = fontSizeDraft.roundToInt()) }
                            },
                            valueRange = 14f..32f
                        )
                        Text("Background Opacity: ${(bgOpacityDraft * 100).roundToInt()}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = bgOpacityDraft,
                            onValueChange = { bgOpacityDraft = it },
                            onValueChangeFinished = {
                                scope.launch { prefs.updateSubtitleSettings(bgOpacity = bgOpacityDraft) }
                            },
                            valueRange = 0f..1f
                        )
                        Text("${strings.subtitleDelayLabel}: ${subDelayDraft.roundToInt()} ms", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Slider(
                            value = subDelayDraft,
                            onValueChange = { subDelayDraft = it },
                            onValueChangeFinished = {
                                scope.launch { prefs.updateSubtitleSettings(delayMs = subDelayDraft.roundToInt().toLong()) }
                            },
                            valueRange = -2000f..2000f
                        )
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.fontStyleLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Sans", "Serif", "Mono").forEach { styleName ->
                                FilterChip(
                                    selected = settings.subtitleFontStyle == styleName,
                                    onClick = { scope.launch { prefs.updateSubtitleSettings(fontStyle = styleName) } },
                                    label = { Text(styleName) }
                                )
                            }
                        }

                        Text("Text Color", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            colors.forEachIndexed { idx, col ->
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            width = if (settings.subtitleColorIndex == idx) 3.dp else 1.dp,
                                            color = if (settings.subtitleColorIndex == idx) MaterialTheme.colorScheme.primary else Color.Gray,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            scope.launch { prefs.updateSubtitleSettings(colorIndex = idx) }
                                        }
                                )
                            }
                        }
                        Text("Position", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Bottom", "Top").forEach { pos ->
                                FilterChip(
                                    selected = settings.subtitlePosition == pos,
                                    onClick = { scope.launch { prefs.updateSubtitleSettings(position = pos) } },
                                    label = { Text(pos) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppearanceScreen(
    strings: SvideoStrings,
    settings: SvideoSettings,
    onSelectPalette: (ThemePalette) -> Unit,
    onSelectMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onContrastChange: (Int) -> Unit,
    onSelectStyleTone: (String) -> Unit = {},
    onToggleWavyProgress: (Boolean) -> Unit,
    onTogglePlayerTint: (Boolean) -> Unit = {},
    onBack: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.appearanceTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live Material You Phone Preview & Active Swatch Matrix (matching 6bde591b)
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerHigh)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Mini Phone Preview
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = scheme.surface,
                            border = androidx.compose.foundation.BorderStroke(2.dp, scheme.outlineVariant),
                            modifier = Modifier
                                .width(190.dp)
                                .height(110.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = scheme.primaryContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(8.dp),
                                        contentAlignment = Alignment.BottomStart
                                    ) {
                                        Text(
                                            text = "SVIDEO ${settings.styleTone}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(scheme.primary, scheme.secondary, scheme.tertiary, scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer).forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(18.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(col)
                                        )
                                    }
                                }
                            }
                        }

                        // Real Live Hex Swatch Labels
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            HexSwatchPill("Primary", scheme.primary)
                            HexSwatchPill("Secondary", scheme.secondary)
                            HexSwatchPill("Tertiary", scheme.tertiary)
                        }
                    }
                }
            }

            item {
                ToggleSettingCard(
                    title = "Dynamic Color (Monet Engine)",
                    subtitle = "Material 3 wallpaper color extraction on Android 12+",
                    checked = settings.dynamicColorEnabled && settings.themePalette == ThemePalette.MONET,
                    onCheckedChange = { enabled ->
                        onToggleDynamicColor(enabled)
                        if (enabled) onSelectPalette(ThemePalette.MONET)
                    }
                )
            }

            item {
                Text("Regional & Expressive Palettes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            // 2x2 Regional Palette Grid with 4-color bars
            item {
                val regionalGrid = listOf(
                    Triple(
                        ThemePalette.ATLAS,
                        "ألوان الأطلس الترابية",
                        listOf(Color(0xFF9C4221), Color(0xFFC27238), Color(0xFFD8AF73), Color(0xFF3E6C47))
                    ),
                    Triple(
                        ThemePalette.MEDITERRANEAN,
                        "ألوان المتوسط الزرقاء",
                        listOf(Color(0xFF344594), Color(0xFF1F7CA8), Color(0xFF56B1DC), Color(0xFF6DB8B5))
                    ),
                    Triple(
                        ThemePalette.SAHARA,
                        "ألوان الصحراء الذهبية",
                        listOf(Color(0xFFD39F28), Color(0xFFF0C251), Color(0xFFE0B467), Color(0xFFC06E26))
                    ),
                    Triple(
                        ThemePalette.OASIS,
                        "ألوان النخيل والواحات",
                        listOf(Color(0xFF728640), Color(0xFF8FA767), Color(0xFF3B8B59), Color(0xFFE2E6B8))
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    regionalGrid.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { (pal, title, swatches) ->
                                val selected = settings.themePalette == pal
                                Card(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onSelectPalette(pal) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) scheme.primaryContainer else scheme.surfaceContainerLow
                                    ),
                                    border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, scheme.primary) else null
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        ) {
                                            swatches.forEach { c ->
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight()
                                                        .background(c)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (selected) {
                                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Extra Expressive choices (Midnight Cinema & System Monet)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            ThemePalette.MIDNIGHT to "Midnight Cinema",
                            ThemePalette.MONET to "System Monet"
                        ).forEach { (pal, label) ->
                            FilterChip(
                                selected = settings.themePalette == pal,
                                onClick = { onSelectPalette(pal) },
                                label = { Text(label) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Style Tone Chips (Tonal, Vibrant, Expressive, Spritz)
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.styleToneLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf("Tonal", "Vibrant", "Expressive", "Spritz").forEach { tone ->
                                FilterChip(
                                    selected = settings.styleTone == tone,
                                    onClick = { onSelectStyleTone(tone) },
                                    leadingIcon = if (settings.styleTone == tone) {
                                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    label = { Text(tone) },
                                    modifier = Modifier.testTag("style_tone_$tone")
                                )
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = scheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val modes = listOf(ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark", ThemeMode.SYSTEM to "System")
                            modes.forEachIndexed { idx, (mode, label) ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSelectMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size)
                                ) { Text(label) }
                            }
                        }
                    }
                }
            }

            item {
                ToggleSettingCard(
                    title = "Wavy Progress Bar Animation",
                    subtitle = "Expressive animated wave scrubber in video player",
                    checked = settings.wavyProgressBar,
                    onCheckedChange = onToggleWavyProgress
                )
            }

            item {
                ToggleSettingCard(
                    title = "Player Surface Dynamic Tinting",
                    subtitle = "Apply selected palette tint to player controls dock",
                    checked = settings.playerControlsTinting,
                    onCheckedChange = onTogglePlayerTint
                )
            }

            item {
                ToggleSettingCard(
                    title = "High Contrast Mode",
                    subtitle = "Sharper contrast for bright outdoor viewing",
                    checked = settings.contrastLevel == 2,
                    onCheckedChange = { onContrastChange(if (it) 2 else 1) }
                )
            }

            // Live Mini-Player Preview Bar at Bottom
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (settings.playerControlsTinting) scheme.primaryContainer else scheme.surfaceContainerHigh
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = scheme.primary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = scheme.onPrimary)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mini-Player Live Preview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("SVIDEO • ${settings.themePalette.name} • ${settings.styleTone}", style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.Filled.SkipPrevious, contentDescription = null)
                            Icon(Icons.Filled.Pause, contentDescription = null)
                            Icon(Icons.Filled.SkipNext, contentDescription = null)
                        }
                        WavyVideoProgressBar(
                            progress = 0.62f,
                            isPlaying = true,
                            wavyEnabled = settings.wavyProgressBar,
                            onSeekFraction = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HexSwatchPill(label: String, color: Color) {
    val hex = String.format("#%06X", 0xFFFFFF and color.toArgb())
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Text(hex, style = MaterialTheme.typography.labelSmall, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KidsSpaceScreen(
    strings: SvideoStrings,
    settings: SvideoSettings,
    prefs: AppPreferencesRepository,
    kidsVideos: List<VideoEntity>,
    timerRemainingSec: Int?,
    timerExpired: Boolean,
    onResetTimer: () -> Unit,
    onPlayVideo: (Long) -> Unit,
    onToggleFavorite: (VideoEntity) -> Unit,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var timerDraft by remember(settings.kidsTimerMinutes) { mutableFloatStateOf(settings.kidsTimerMinutes.toFloat()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.kidsSpaceTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.img_kids_banner),
                            contentDescription = strings.kidsSpaceTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                        )
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(strings.kidsSpaceTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(strings.kidsSpaceSubtitle, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Screen Time Timer (${timerDraft.roundToInt()} min)", style = MaterialTheme.typography.titleSmall)
                            }
                            Switch(
                                checked = settings.kidsTimerEnabled,
                                onCheckedChange = { scope.launch { prefs.updateKidsSettings(timerEnabled = it) } }
                            )
                        }
                        Slider(
                            value = timerDraft,
                            onValueChange = { timerDraft = it },
                            onValueChangeFinished = {
                                scope.launch { prefs.updateKidsSettings(timerMinutes = timerDraft.roundToInt()) }
                            },
                            valueRange = 10f..120f
                        )
                        if (timerRemainingSec != null) {
                            val mins = timerRemainingSec / 60
                            val secs = timerRemainingSec % 60
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (timerExpired) "Time's up! Playback paused." else "Remaining: ${mins}m ${secs}s",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (timerExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                                Button(onClick = onResetTimer) { Text("Reset Timer") }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Age Filter", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("3-5", "6-9", "10-12").forEach { age ->
                                FilterChip(
                                    selected = settings.kidsAgeFilter == age,
                                    onClick = { scope.launch { prefs.updateKidsSettings(ageFilter = age) } },
                                    label = { Text("$age yrs") }
                                )
                            }
                        }
                    }
                }
            }

            item {
                ToggleSettingCard(
                    title = "Child Lock in Player",
                    subtitle = "Lock player screen exit by default for kids",
                    checked = settings.kidLockDefault,
                    onCheckedChange = { scope.launch { prefs.updateGestureSettings(kidLockDefault = it) } }
                )
            }

            item {
                Text("Family & Animation Videos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            items(kidsVideos.size, key = { idx -> kidsVideos[idx].id }) { idx ->
                val vid = kidsVideos[idx]
                VideoListRowCard(
                    video = vid,
                    onClick = { onPlayVideo(vid.id) },
                    onToggleFavorite = { onToggleFavorite(vid) },
                    onMoreClick = { onPlayVideo(vid.id) }
                )
            }
        }
    }
}

@Composable
fun ToggleSettingCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
