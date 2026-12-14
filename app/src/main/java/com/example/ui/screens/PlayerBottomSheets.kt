package com.example.ui.screens

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.db.PlaylistEntity
import com.example.data.db.VideoNoteEntity
import com.example.data.prefs.SvideoSettings
import com.example.hardware.NetworkTelemetry
import com.example.player.AudioFxState
import com.example.player.OutputRouteInfo
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDurationMs
import com.example.ui.i18n.SvideoStrings
import com.example.ui.viewmodel.PlayerUiState
import com.example.ui.viewmodel.RepeatModeOption
import kotlin.math.roundToInt

enum class ActivePlayerSheet {
    NONE,
    OPTIONS,
    AUDIO_EQ,
    SUBTITLES,
    QUALITY_SPEED,
    CAST_REMOTE,
    TECH_INFO,
    ADD_TO_PLAYLIST,
    VIDEO_NOTES,
    SLEEP_TIMER,
    AB_LOOP
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerSheetHost(
    activeSheet: ActivePlayerSheet,
    strings: SvideoStrings,
    playerState: PlayerUiState,
    settings: SvideoSettings,
    audioFxState: AudioFxState,
    outputRoutes: List<OutputRouteInfo>,
    networkTelemetry: NetworkTelemetry,
    playlists: List<PlaylistEntity>,
    notes: List<VideoNoteEntity>,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onToggleLoop: () -> Unit,
    onEnterPip: () -> Unit,
    onLockScreen: () -> Unit,
    onSwitchSheet: (ActivePlayerSheet) -> Unit,
    onOpenFullEqualizer: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectQuality: (String, Int) -> Unit,
    onUpdateDataSaver: (Boolean?, Boolean?) -> Unit,
    onPickSubtitleFile: () -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleStyleChange: (String?, Int?, Long?) -> Unit,
    onSelectAudioTrack: (Int, Int) -> Unit = { _, _ -> },
    onSelectSubtitleTrack: (Int, Int) -> Unit = { _, _ -> },
    onDisableSubtitles: () -> Unit = {},
    onSetSleepTimer: (Int) -> Unit = {},
    onSetAbA: () -> Unit = {},
    onSetAbB: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    onToggleAudioOnly: () -> Unit = {},
    onCaptureFrame: () -> Unit = {},
    onBassBoostChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onAudioSyncChange: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onPlayNext: () -> Unit,
    onOpenSystemCast: () -> Unit,
    onRefreshRoutes: () -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    if (activeSheet == ActivePlayerSheet.NONE) return
    val video = playerState.currentVideo
    val context = LocalContext.current

    ModalBottomSheet(onDismissRequest = onDismiss) {
        when (activeSheet) {
            ActivePlayerSheet.OPTIONS -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = video?.title ?: "Video Options",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.Share, strings.share, Modifier.weight(1f)) {
                            onDismiss(); onShare()
                        }
                        OptionActionTile(Icons.Filled.Equalizer, strings.audioAndEq, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.AUDIO_EQ)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.Subtitles, strings.subtitles, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.SUBTITLES)
                        }
                        val repeatLabel = when (playerState.repeatMode) {
                            RepeatModeOption.OFF -> strings.repeatOff
                            RepeatModeOption.ONE -> strings.repeatOne
                            RepeatModeOption.ALL -> strings.repeatAll
                        }
                        OptionActionTile(
                            if (playerState.repeatMode == RepeatModeOption.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            repeatLabel,
                            Modifier.weight(1f)
                        ) {
                            onToggleLoop(); onDismiss()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.PictureInPictureAlt, strings.pipMode, Modifier.weight(1f)) {
                            onDismiss(); onEnterPip()
                        }
                        OptionActionTile(Icons.Filled.Cast, strings.castTv, Modifier.weight(1f)) {
                            onRefreshRoutes(); onSwitchSheet(ActivePlayerSheet.CAST_REMOTE)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.Lock, strings.lockScreen, Modifier.weight(1f)) {
                            onDismiss(); onLockScreen()
                        }
                        OptionActionTile(Icons.Filled.PlaylistAdd, strings.navPlaylists, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.ADD_TO_PLAYLIST)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.Settings, strings.qualitySpeed, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.QUALITY_SPEED)
                        }
                        OptionActionTile(Icons.AutoMirrored.Filled.Comment, strings.notesTitle, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.VIDEO_NOTES)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.Timer, strings.sleepTimer, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.SLEEP_TIMER)
                        }
                        OptionActionTile(Icons.Filled.RepeatOne, strings.abLoop, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.AB_LOOP)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(
                            Icons.Filled.Headphones,
                            "${strings.audioOnlyMode}: ${if (playerState.audioOnlyMode) "ON" else "OFF"}",
                            Modifier.weight(1f)
                        ) {
                            onToggleAudioOnly(); onDismiss()
                        }
                        OptionActionTile(Icons.Filled.CameraAlt, strings.captureFrame, Modifier.weight(1f)) {
                            onCaptureFrame(); onDismiss()
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OptionActionTile(Icons.Filled.Info, strings.videoInfo, Modifier.weight(1f)) {
                            onSwitchSheet(ActivePlayerSheet.TECH_INFO)
                        }
                        Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.close)
                    }
                }
            }

            ActivePlayerSheet.AUDIO_EQ -> {
                var bassSlider by remember(audioFxState.bassBoostStrength) {
                    mutableFloatStateOf(audioFxState.bassBoostStrength.toFloat())
                }
                var loudSlider by remember(audioFxState.loudnessGainMb) {
                    mutableFloatStateOf(audioFxState.loudnessGainMb.toFloat())
                }
                var syncSlider by remember(settings.audioSyncDelayMs) {
                    mutableFloatStateOf(settings.audioSyncDelayMs.toFloat())
                }
                val activeDevice = outputRoutes.firstOrNull { it.isActive } ?: outputRoutes.firstOrNull()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.audioAndEq, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { onDismiss(); onOpenFullEqualizer() }) {
                            Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Full EQ")
                        }
                    }

                    activeDevice?.let { dev ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Filled.Speaker, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                Column {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(dev.typeLabel, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    if (playerState.audioTracks.isNotEmpty()) {
                        Text("Audio Tracks (Tap to switch)", style = MaterialTheme.typography.titleSmall)
                        playerState.audioTracks.forEach { tr ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (tr.isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectAudioTrack(tr.groupIndex, tr.trackIndex) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${tr.label} (${tr.language})", style = MaterialTheme.typography.bodyMedium)
                                    if (tr.isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }

                    Text("Bass Boost (${(bassSlider / 10f).roundToInt()}%)", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = bassSlider,
                        onValueChange = { bassSlider = it },
                        onValueChangeFinished = { onBassBoostChange(bassSlider.roundToInt()) },
                        valueRange = 0f..1000f,
                        enabled = audioFxState.bassBoostSupported
                    )
                    Text("Dialogue Boost (+${(loudSlider / 100f).roundToInt()} dB)", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = loudSlider,
                        onValueChange = { loudSlider = it },
                        onValueChangeFinished = { onLoudnessChange(loudSlider.roundToInt()) },
                        valueRange = 0f..1500f,
                        enabled = audioFxState.loudnessSupported
                    )

                    Text("${strings.audioSyncLabel}: ${syncSlider.roundToInt()} ms", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = syncSlider,
                        onValueChange = { syncSlider = it },
                        onValueChangeFinished = { onAudioSyncChange(syncSlider.roundToInt().toLong()) },
                        valueRange = -500f..500f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-250L, 0L, 250L).forEach { ms ->
                            FilterChip(
                                selected = syncSlider.roundToInt().toLong() == ms,
                                onClick = {
                                    syncSlider = ms.toFloat()
                                    onAudioSyncChange(ms)
                                },
                                label = { Text("${if (ms > 0) "+" else ""}${ms}ms") }
                            )
                        }
                    }
                }
            }

            ActivePlayerSheet.SUBTITLES -> {
                val subColors = listOf(Color.White, Color(0xFFFFEB3B), Color(0xFFFFB300), Color(0xFF4DD0E1), Color(0xFF81C784))
                var fontSlider by remember(settings.subtitleFontSizeSp) { mutableFloatStateOf(settings.subtitleFontSizeSp.toFloat()) }
                var delaySlider by remember(settings.subtitleDelayMs) { mutableFloatStateOf(settings.subtitleDelayMs.toFloat()) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.subtitles, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                    // Live Cinema Subtitle Preview Box (matching 25a86fbe)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF131720)),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (settings.subtitlesEnabled) {
                            Surface(
                                color = Color.Black.copy(alpha = settings.subtitleBgOpacity),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Text(
                                    text = "SVIDEO Live Subtitle Preview",
                                    color = subColors.getOrElse(settings.subtitleColorIndex) { Color.White },
                                    fontSize = fontSlider.sp,
                                    fontFamily = when (settings.subtitleFontStyle) {
                                        "Serif" -> FontFamily.Serif
                                        "Mono" -> FontFamily.Monospace
                                        else -> FontFamily.SansSerif
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Enable Subtitles", style = MaterialTheme.typography.titleSmall)
                        Switch(checked = settings.subtitlesEnabled, onCheckedChange = onToggleSubtitles)
                    }

                    // Font Style Chips
                    Text(strings.fontStyleLabel, style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Sans", "Serif", "Mono").forEach { style ->
                            FilterChip(
                                selected = settings.subtitleFontStyle == style,
                                onClick = { onSubtitleStyleChange(style, null, null) },
                                label = { Text(style) }
                            )
                        }
                    }

                    // Color Swatches
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        subColors.forEachIndexed { idx, color ->
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(
                                        width = if (settings.subtitleColorIndex == idx) 3.dp else 1.dp,
                                        color = if (settings.subtitleColorIndex == idx) MaterialTheme.colorScheme.primary else Color.Gray,
                                        shape = CircleShape
                                    )
                                    .clickable { onSubtitleStyleChange(null, idx, null) }
                            )
                        }
                    }

                    Text("Font Size (${fontSlider.roundToInt()}sp)", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = fontSlider,
                        onValueChange = { fontSlider = it },
                        onValueChangeFinished = { onSubtitleSizeChange(fontSlider.roundToInt()) },
                        valueRange = 14f..32f
                    )

                    Text("${strings.subtitleDelayLabel}: ${delaySlider.roundToInt()} ms", style = MaterialTheme.typography.titleSmall)
                    Slider(
                        value = delaySlider,
                        onValueChange = { delaySlider = it },
                        onValueChangeFinished = { onSubtitleStyleChange(null, null, delaySlider.roundToInt().toLong()) },
                        valueRange = -2000f..2000f
                    )

                    Button(
                        onClick = onPickSubtitleFile,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Load External .SRT / .VTT File")
                    }
                    OutlinedButton(
                        onClick = {
                            onDisableSubtitles()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.subtitlesOff)
                    }
                    if (playerState.subtitleTracks.isNotEmpty()) {
                        Text("Subtitle Tracks (Tap to switch)", style = MaterialTheme.typography.titleSmall)
                        playerState.subtitleTracks.forEach { st ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (st.isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSubtitleTrack(st.groupIndex, st.trackIndex) }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${st.label} (${st.language})", style = MaterialTheme.typography.bodyMedium)
                                    if (st.isSelected) {
                                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ActivePlayerSheet.QUALITY_SPEED -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.qualitySpeed, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                    // Active Quality Card with green ACTIVE pill + real NetworkTelemetry Mbps (step_1_media_4)
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(playerState.selectedQualityLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.NetworkCheck, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "${networkTelemetry.transportLabel} • ${String.format("%.1f", networkTelemetry.downstreamMbps)} Mbps",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF1B8E4B)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Playback Speed (${playerState.playbackSpeed}x)", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = {
                                    val next = ((playerState.playbackSpeed - 0.25f) * 100f).roundToInt() / 100f
                                    onSelectSpeed(next.coerceAtLeast(0.25f))
                                }
                            ) { Text("-0.25x") }
                            OutlinedButton(
                                onClick = {
                                    val next = ((playerState.playbackSpeed + 0.25f) * 100f).roundToInt() / 100f
                                    onSelectSpeed(next.coerceAtMost(3.0f))
                                }
                            ) { Text("+0.25x") }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 2.5f).forEach { spd ->
                            FilterChip(
                                selected = playerState.playbackSpeed == spd,
                                onClick = { onSelectSpeed(spd) },
                                label = { Text("${spd}x") }
                            )
                        }
                    }

                    Text("Video Quality Tier", style = MaterialTheme.typography.titleSmall)
                    val qOpts = listOf(
                        "Auto (Max)" to 0,
                        "4K UHD (2160p)" to 18_000_000,
                        "1080p Full HD" to 8_000_000,
                        "720p HD" to 4_000_000,
                        "480p Data Saver" to 1_500_000,
                        "360p Low Bandwidth" to 750_000
                    )
                    qOpts.forEach { (label, bitrate) ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectQuality(label, bitrate) },
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (playerState.selectedQualityLabel == label) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(label, style = MaterialTheme.typography.bodyMedium)
                                if (playerState.selectedQualityLabel == label) {
                                    Icon(Icons.Filled.Check, contentDescription = null)
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Data Saver on 4G / 5G", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = settings.dataSaverCellular,
                            onCheckedChange = { onUpdateDataSaver(it, null) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("4K on Wi-Fi Only", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = settings.wifiOnly4K,
                            onCheckedChange = { onUpdateDataSaver(null, it) }
                        )
                    }
                }
            }

            ActivePlayerSheet.CAST_REMOTE -> {
                val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
                val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
                var volPct by remember {
                    mutableIntStateOf(((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f) / maxVol).roundToInt())
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.castTv, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        IconButton(onClick = onOpenSystemCast) {
                            Icon(Icons.Filled.Cast, contentDescription = "Cast Settings")
                        }
                    }

                    // Active Media Banner
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Cast, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = video?.title ?: "Active Media Session",
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = outputRoutes.firstOrNull { it.isActive }?.name ?: "Device Output",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Circular D-Pad TV Remote (matching step_1_media_1)
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.size(164.dp)
                    ) {
                        Box(modifier = Modifier.padding(10.dp)) {
                            IconButton(
                                onClick = {
                                    val next = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) + 1).coerceAtMost(maxVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    volPct = ((next * 100f) / maxVol).roundToInt()
                                },
                                modifier = Modifier.align(Alignment.TopCenter)
                            ) {
                                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = "Vol Up")
                            }
                            IconButton(
                                onClick = {
                                    val next = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) - 1).coerceAtLeast(0)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                    volPct = ((next * 100f) / maxVol).roundToInt()
                                },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Vol Down")
                            }
                            IconButton(
                                onClick = { onSeekBy(-10_000L) },
                                modifier = Modifier.align(Alignment.CenterStart)
                            ) {
                                Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Seek Back")
                            }
                            IconButton(
                                onClick = { onSeekBy(10_000L) },
                                modifier = Modifier.align(Alignment.CenterEnd)
                            ) {
                                Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Seek Forward")
                            }
                            FilledIconButton(
                                onClick = onPlayPause,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(54.dp)
                                    .align(Alignment.Center)
                            ) {
                                Text("OK", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Volume Bar + Slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null)
                        Slider(
                            value = volPct.toFloat(),
                            onValueChange = { pct ->
                                volPct = pct.roundToInt()
                                val target = ((pct / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                            },
                            valueRange = 0f..100f,
                            modifier = Modifier.weight(1f)
                        )
                        Text("$volPct%", style = MaterialTheme.typography.labelMedium)
                    }

                    // Transport Controls Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { onSeekTo(0L) }) {
                                Icon(Icons.Filled.SkipPrevious, contentDescription = "Restart")
                            }
                            IconButton(onClick = { onSeekBy(-10_000L) }) {
                                Icon(Icons.Filled.FastRewind, contentDescription = "-10s")
                            }
                            FilledIconButton(
                                onClick = onPlayPause,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (playerState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Play/Pause"
                                )
                            }
                            IconButton(onClick = { onSeekBy(10_000L) }) {
                                Icon(Icons.Filled.FastForward, contentDescription = "+10s")
                            }
                            IconButton(onClick = onPlayNext) {
                                Icon(Icons.Filled.SkipNext, contentDescription = "Next")
                            }
                        }
                    }

                    // Quick Toggles Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                                volPct = 0
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mute", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onSwitchSheet(ActivePlayerSheet.SUBTITLES) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.subtitles, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Text("Discovered Audio & Display Routes", style = MaterialTheme.typography.titleSmall, modifier = Modifier.align(Alignment.Start))
                    outputRoutes.forEach { route ->
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (route.isActive) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(
                                        imageVector = if (route.isWirelessOrExternal) Icons.Filled.Cast else Icons.Filled.Speaker,
                                        contentDescription = null
                                    )
                                    Column {
                                        Text(route.name, style = MaterialTheme.typography.titleSmall)
                                        Text(route.typeLabel, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (route.isActive) {
                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                                        Text(
                                            "ACTIVE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onOpenSystemCast,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Cast, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Open Android Wireless Cast Settings")
                    }
                }
            }

            ActivePlayerSheet.TECH_INFO -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(strings.videoInfo, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val w = if (playerState.videoWidth > 0) playerState.videoWidth else (video?.width ?: 0)
                    val h = if (playerState.videoHeight > 0) playerState.videoHeight else (video?.height ?: 0)
                    InfoPair("Title", video?.title ?: "-")
                    InfoPair("Folder", video?.folderName ?: "-")
                    InfoPair("Resolution", if (w > 0 && h > 0) "${w}x${h} (${if (h > w) "Portrait" else "Landscape"})" else "Adaptive")
                    if (playerState.videoCodec.isNotBlank()) InfoPair("Video Codec", playerState.videoCodec)
                    if (playerState.videoFps > 0f) InfoPair("Frame Rate", "${playerState.videoFps.roundToInt()} fps")
                    if (playerState.audioCodec.isNotBlank()) InfoPair("Audio Codec", playerState.audioCodec)
                    if (playerState.audioChannels > 0) {
                        val hz = if (playerState.audioSampleRateHz > 0) " • ${playerState.audioSampleRateHz / 1000} kHz" else ""
                        InfoPair("Audio Channels", "${playerState.audioChannels} ch$hz")
                    }
                    InfoPair("MIME Type", video?.mimeType ?: "-")
                    InfoPair("Duration", formatDurationMs(playerState.durationMs))
                    InfoPair("Decoder Mode", settings.decoderMode)
                    if ((video?.bitrate ?: 0) > 0) {
                        InfoPair("Bitrate", "${(video!!.bitrate / 1000)} kbps")
                    }
                    val sz = formatBytes(video?.sizeBytes ?: 0L)
                    if (sz.isNotEmpty()) InfoPair("File Size", sz)
                    InfoPair("Source", if (video?.isStream == true) "Network / IPTV Stream" else "Device Storage (SAF / Picker)")
                }
            }

            ActivePlayerSheet.ADD_TO_PLAYLIST -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Add to Playlist", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    LazyColumn(modifier = Modifier.height(220.dp)) {
                        items(playlists) { pl ->
                            ListItem(
                                headlineContent = { Text(pl.name) },
                                supportingContent = { Text(pl.description) },
                                modifier = Modifier.clickable {
                                    onAddToPlaylist(pl.id)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }

            ActivePlayerSheet.VIDEO_NOTES -> {
                var noteInput by remember { mutableStateOf("") }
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
                        Text(strings.notesTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "@ ${formatDurationMs(playerState.positionMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = { Text(strings.addNotePlaceholder) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledIconButton(
                            onClick = {
                                if (noteInput.isNotBlank()) {
                                    onAddNote(noteInput)
                                    noteInput = ""
                                }
                            },
                            enabled = noteInput.isNotBlank()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Save Note")
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(notes, key = { it.id }) { note ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSeekTo(note.timestampMs) },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(note.author, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    text = formatDurationMs(note.timestampMs),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(note.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    IconButton(onClick = { onDeleteNote(note.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete Note")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ActivePlayerSheet.SLEEP_TIMER -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.sleepTimer, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    playerState.sleepTimerRemainingSec?.let { rem ->
                        Text(
                            text = "${rem / 60}m ${rem % 60}s ${strings.remainingLabel}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (playerState.sleepAfterCurrentVideo) {
                        Text(
                            text = "Active: Stop at end of current video",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            0 to "Off",
                            15 to "15m",
                            30 to "30m",
                            45 to "45m",
                            60 to "60m",
                            -1 to "End of Video"
                        ).forEach { (mins, label) ->
                            val isActive = when {
                                mins == 0 -> playerState.sleepTimerRemainingSec == null && !playerState.sleepAfterCurrentVideo
                                mins < 0 -> playerState.sleepAfterCurrentVideo
                                else -> playerState.sleepTimerRemainingSec != null && !playerState.sleepAfterCurrentVideo
                            }
                            FilterChip(
                                selected = isActive,
                                onClick = {
                                    onSetSleepTimer(mins)
                                    onDismiss()
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            ActivePlayerSheet.AB_LOOP -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.abLoop, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Point A", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = playerState.abLoopStartMs?.let(::formatDurationMs) ?: "--:--",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Point B", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    text = playerState.abLoopEndMs?.let(::formatDurationMs) ?: "--:--",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = onSetAbA, modifier = Modifier.weight(1f)) {
                            Text("Set A")
                        }
                        Button(
                            onClick = onSetAbB,
                            enabled = playerState.abLoopStartMs != null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Set B")
                        }
                        OutlinedButton(onClick = onClearAbLoop, modifier = Modifier.weight(1f)) {
                            Text("Clear")
                        }
                    }
                }
            }

            ActivePlayerSheet.NONE -> Unit
        }
    }
}

@Composable
private fun OptionActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun InfoPair(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
    }
}
