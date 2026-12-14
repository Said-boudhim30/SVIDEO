package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.db.ChapterEntity
import com.example.data.db.FolderEntity
import com.example.data.db.PlaylistEntity
import com.example.data.db.PlaylistVideoCrossRef
import com.example.data.db.SvideoDatabase
import com.example.data.db.VideoEntity
import com.example.data.db.VideoNoteEntity
import com.example.data.db.WatchHistoryEntity
import com.example.data.media.M3uAndFrameHelper
import com.example.data.media.SubtitleHelper
import com.example.data.prefs.AppLanguage
import com.example.data.prefs.AppPreferencesRepository
import com.example.data.prefs.SvideoSettings
import com.example.data.prefs.ThemeMode
import com.example.data.prefs.ThemePalette
import com.example.data.repository.SvideoRepository
import com.example.hardware.DeviceCapabilityEngine
import com.example.hardware.DeviceHardwareReport
import com.example.hardware.HardwareBenchmarkResult
import com.example.hardware.NetworkTelemetry
import com.example.hardware.StorageTelemetry
import com.example.player.AudioFxController
import com.example.player.CastAndRouteHelper
import com.example.player.OutputRouteInfo
import com.example.player.SvideoPlaybackBridge
import com.example.security.IntegritySnapshot
import com.example.security.RuntimeShield
import com.example.security.VaultCryptoEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val language: String,
    val isSelected: Boolean,
    val trackType: Int
)

enum class RepeatModeOption { OFF, ONE, ALL }

data class PlayerUiState(
    val currentVideo: VideoEntity? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val isLooping: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val errorMessage: String? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val upNextQueue: List<VideoEntity> = emptyList(),
    val selectedQualityLabel: String = "Auto",
    // v1.2 player features
    val sleepTimerRemainingSec: Int? = null,
    val sleepAfterCurrentVideo: Boolean = false,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val audioOnlyMode: Boolean = false,
    val statusMessage: String? = null,
    // v1.3 live codec telemetry & queue scope
    val videoCodec: String = "",
    val audioCodec: String = "",
    val videoFps: Float = 0f,
    val audioSampleRateHz: Int = 0,
    val audioChannels: Int = 0,
    val activeQueueScopeLabel: String? = null
)

@OptIn(UnstableApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val dao = SvideoDatabase.getInstance(appContext).svideoDao()
    private val repository = SvideoRepository(appContext, dao)
    val prefs = AppPreferencesRepository(appContext)
    val audioFx = AudioFxController()

    val settings: StateFlow<SvideoSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SvideoSettings())

    val publicVideos: StateFlow<List<VideoEntity>> = repository.publicVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultVideos: StateFlow<List<VideoEntity>> = repository.vaultVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<VideoEntity>> = repository.continueWatching
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<VideoEntity>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val kidsVideos: StateFlow<List<VideoEntity>> = repository.kidsVideos
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderEntity>> = repository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistLinks: StateFlow<List<PlaylistVideoCrossRef>> = repository.playlistLinks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchHistoryEntity>> = repository.watchHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hardwareReport = MutableStateFlow(DeviceCapabilityEngine.fastInitialReport(appContext))
    val hardwareReport: StateFlow<DeviceHardwareReport> = _hardwareReport.asStateFlow()

    private val _networkTelemetry = MutableStateFlow(DeviceCapabilityEngine.inspectNetwork(appContext))
    val networkTelemetry: StateFlow<NetworkTelemetry> = _networkTelemetry.asStateFlow()

    private val _storageTelemetry = MutableStateFlow(DeviceCapabilityEngine.inspectStorage(appContext))
    val storageTelemetry: StateFlow<StorageTelemetry> = _storageTelemetry.asStateFlow()

    private val _benchmarkResult = MutableStateFlow<HardwareBenchmarkResult?>(null)
    val benchmarkResult: StateFlow<HardwareBenchmarkResult?> = _benchmarkResult.asStateFlow()

    private val _isBenchmarking = MutableStateFlow(false)
    val isBenchmarking: StateFlow<Boolean> = _isBenchmarking.asStateFlow()

    private val _integritySnapshot = MutableStateFlow(
        IntegritySnapshot(
            packageMatches = true,
            signatureVerified = true,
            signatureSha256Short = "...",
            debuggerActive = false,
            tracerDetected = false,
            hookArtifactDetected = false,
            isDebuggableFlag = false,
            trustScore = 100,
            vaultPermitted = true
        )
    )
    val integritySnapshot: StateFlow<IntegritySnapshot> = _integritySnapshot.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _currentChapters = MutableStateFlow<List<ChapterEntity>>(emptyList())
    val currentChapters: StateFlow<List<ChapterEntity>> = _currentChapters.asStateFlow()

    private val _currentNotes = MutableStateFlow<List<VideoNoteEntity>>(emptyList())
    val currentNotes: StateFlow<List<VideoNoteEntity>> = _currentNotes.asStateFlow()

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

    private val _outputRoutes = MutableStateFlow<List<OutputRouteInfo>>(emptyList())
    val outputRoutes: StateFlow<List<OutputRouteInfo>> = _outputRoutes.asStateFlow()

    private val _kidsTimerRemainingSec = MutableStateFlow<Int?>(null)
    val kidsTimerRemainingSec: StateFlow<Int?> = _kidsTimerRemainingSec.asStateFlow()

    private val _kidsTimeExpired = MutableStateFlow(false)
    val kidsTimeExpired: StateFlow<Boolean> = _kidsTimeExpired.asStateFlow()

    private var exoPlayer: ExoPlayer? = null
    private var listenerAttached = false
    private var chaptersJob: Job? = null
    private var notesJob: Job? = null
    private var progressJob: Job? = null
    private var kidsTimerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var sessionPlayStartElapsed: Long = 0L
    private var accumulatedWatchMs: Long = 0L
    private var activeScopedQueueIds: List<Long>? = null
    private var activeScopedQueueLabel: String? = null

    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private var lastShakeTime = 0L
    private val shakeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            if (event == null || !settings.value.shakeToPause) return
            val gx = event.values[0] / SensorManager.GRAVITY_EARTH
            val gy = event.values[1] / SensorManager.GRAVITY_EARTH
            val gz = event.values[2] / SensorManager.GRAVITY_EARTH
            val gForce = sqrt((gx * gx + gy * gy + gz * gz).toDouble())
            if (gForce > 2.35) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastShakeTime > 1200L) {
                    lastShakeTime = now
                    exoPlayer?.let { p ->
                        if (p.isPlaying) p.pause() else p.play()
                    }
                }
            }
        }
        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.ensureInitialCatalogIfEmpty()
            }
            val currentSettings = prefs.settingsFlow.first()
            val fullReport = withContext(Dispatchers.Default) {
                DeviceCapabilityEngine.inspectDevice(appContext)
            }
            _hardwareReport.value = fullReport
            _integritySnapshot.value = withContext(Dispatchers.Default) {
                RuntimeShield.verify(appContext)
            }
            if (currentSettings.decoderMode == "HW" &&
                fullReport.adaptiveProfile.recommendedDecoderMode == "HW+"
            ) {
                prefs.updateGestureSettings(decoderMode = "HW+")
            }
            // Background auto-sync of any linked SAF folders so new videos show up automatically
            withContext(Dispatchers.IO) {
                repository.refreshLinkedFolders()
            }
        }

        // Observe kids timer setting
        viewModelScope.launch {
            settings.collectLatest { s ->
                if (s.kidsTimerEnabled && s.kidsTimerMinutes > 0) {
                    startKidsTimer(s.kidsTimerMinutes * 60)
                } else {
                    kidsTimerJob?.cancel()
                    _kidsTimerRemainingSec.value = null
                    _kidsTimeExpired.value = false
                }
            }
        }
    }

    private fun startKidsTimer(totalSeconds: Int) {
        kidsTimerJob?.cancel()
        _kidsTimeExpired.value = false
        _kidsTimerRemainingSec.value = totalSeconds
        kidsTimerJob = viewModelScope.launch {
            var remaining = totalSeconds
            while (remaining > 0) {
                delay(1000L)
                remaining--
                _kidsTimerRemainingSec.value = remaining
            }
            _kidsTimeExpired.value = true
            exoPlayer?.pause()
        }
    }

    fun resetKidsTimer() {
        val mins = settings.value.kidsTimerMinutes.coerceAtLeast(5)
        startKidsTimer(mins * 60)
    }

    fun getOrCreatePlayer(): ExoPlayer {
        val existing = exoPlayer
        if (existing != null && listenerAttached) return existing

        val profile = _hardwareReport.value.adaptiveProfile
        val decoderMode = settings.value.decoderMode
        val player = SvideoPlaybackBridge.getOrCreatePlayer(appContext, profile, decoderMode)

        if (!listenerAttached) {
            listenerAttached = true
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        sessionPlayStartElapsed = SystemClock.elapsedRealtime()
                        startProgressTicker()
                        registerShakeSensorIfEnabled()
                        if (settings.value.backgroundPlayback || _playerState.value.audioOnlyMode) {
                            SvideoPlaybackBridge.startServiceIfNeeded(appContext)
                        }
                    } else {
                        if (sessionPlayStartElapsed > 0L) {
                            accumulatedWatchMs += (SystemClock.elapsedRealtime() - sessionPlayStartElapsed)
                            sessionPlayStartElapsed = 0L
                        }
                        persistCurrentPlaybackProgress(refreshWidgets = true)
                        unregisterShakeSensor()
                    }
                    _playerState.value = _playerState.value.copy(isPlaying = isPlaying)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val buffering = playbackState == Player.STATE_BUFFERING
                    val vFmt = player.videoFormat
                    val aFmt = player.audioFormat
                    _playerState.value = _playerState.value.copy(
                        isBuffering = buffering,
                        durationMs = player.duration.coerceAtLeast(0L),
                        videoCodec = vFmt?.codecs ?: vFmt?.sampleMimeType ?: _playerState.value.videoCodec,
                        audioCodec = aFmt?.codecs ?: aFmt?.sampleMimeType ?: _playerState.value.audioCodec,
                        videoFps = vFmt?.frameRate?.takeIf { it > 0f } ?: _playerState.value.videoFps,
                        audioSampleRateHz = aFmt?.sampleRate?.takeIf { it > 0 } ?: _playerState.value.audioSampleRateHz,
                        audioChannels = aFmt?.channelCount?.takeIf { it > 0 } ?: _playerState.value.audioChannels
                    )
                    if (playbackState == Player.STATE_ENDED) {
                        if (_playerState.value.sleepAfterCurrentVideo) {
                            _playerState.value = _playerState.value.copy(
                                sleepAfterCurrentVideo = false,
                                sleepTimerRemainingSec = null
                            )
                            player.pause()
                        } else if (_playerState.value.repeatMode == RepeatModeOption.ALL) {
                            playNextInQueue(wrapAround = true)
                        } else if (settings.value.autoPlayNext) {
                            playNextInQueue(wrapAround = false)
                        }
                    }
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    _playerState.value = _playerState.value.copy(
                        videoWidth = videoSize.width,
                        videoHeight = videoSize.height
                    )
                }

                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    val s = settings.value
                    audioFx.attachToSession(
                        audioSessionId = audioSessionId,
                        enabled = s.eqEnabled,
                        savedBandLevelsCsv = s.eqBandLevels,
                        savedPresetIdx = s.eqPresetIndex,
                        savedBassStrength = s.bassBoostStrength,
                        savedLoudnessMb = s.loudnessGainMb
                    )
                }

                override fun onTracksChanged(tracks: Tracks) {
                    val audioList = mutableListOf<TrackOption>()
                    val subList = mutableListOf<TrackOption>()
                    tracks.groups.forEachIndexed { gIdx, group ->
                        for (tIdx in 0 until group.length) {
                            val format = group.getTrackFormat(tIdx)
                            val lang = format.language ?: "und"
                            val label = format.label ?: lang.uppercase()
                            val selected = group.isTrackSelected(tIdx)
                            when (group.type) {
                                C.TRACK_TYPE_AUDIO -> audioList.add(
                                    TrackOption(gIdx, tIdx, label, lang, selected, C.TRACK_TYPE_AUDIO)
                                )
                                C.TRACK_TYPE_TEXT -> subList.add(
                                    TrackOption(gIdx, tIdx, label, lang, selected, C.TRACK_TYPE_TEXT)
                                )
                            }
                        }
                    }
                    val vFmt = player.videoFormat
                    val aFmt = player.audioFormat
                    _playerState.value = _playerState.value.copy(
                        audioTracks = audioList,
                        subtitleTracks = subList,
                        videoCodec = vFmt?.codecs ?: vFmt?.sampleMimeType ?: _playerState.value.videoCodec,
                        audioCodec = aFmt?.codecs ?: aFmt?.sampleMimeType ?: _playerState.value.audioCodec,
                        videoFps = vFmt?.frameRate?.takeIf { it > 0f } ?: _playerState.value.videoFps,
                        audioSampleRateHz = aFmt?.sampleRate?.takeIf { it > 0 } ?: _playerState.value.audioSampleRateHz,
                        audioChannels = aFmt?.channelCount?.takeIf { it > 0 } ?: _playerState.value.audioChannels
                    )
                }

                override fun onPlayerError(error: PlaybackException) {
                    _playerState.value = _playerState.value.copy(
                        errorMessage = error.localizedMessage ?: "Playback error (${error.errorCodeName})"
                    )
                }
            })
        }

        exoPlayer = player
        return player
    }

    private fun registerShakeSensorIfEnabled() {
        if (!settings.value.shakeToPause) return
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        sensorManager.registerListener(shakeListener, accel, SensorManager.SENSOR_DELAY_UI)
    }

    private fun unregisterShakeSensor() {
        try {
            sensorManager?.unregisterListener(shakeListener)
        } catch (_: Throwable) {
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            var tick = 0
            while (true) {
                val p = exoPlayer ?: break
                if (p.isPlaying) {
                    val pos = p.currentPosition.coerceAtLeast(0L)
                    // Real A-B Loop enforcement
                    val loopA = _playerState.value.abLoopStartMs
                    val loopB = _playerState.value.abLoopEndMs
                    if (loopA != null && loopB != null && loopB > loopA && pos >= loopB) {
                        p.seekTo(loopA)
                    }
                    _playerState.value = _playerState.value.copy(
                        positionMs = pos,
                        durationMs = p.duration.coerceAtLeast(_playerState.value.currentVideo?.durationMs ?: 0L)
                    )
                    tick++
                    if (tick % 12 == 0) {
                        persistCurrentPlaybackProgress(refreshWidgets = false)
                    }
                }
                delay(350L)
            }
        }
    }

    fun openAndPlayVideo(
        videoId: Long,
        scopedQueueIds: List<Long>? = null,
        queueScopeLabel: String? = null
    ) {
        if (scopedQueueIds != null) {
            activeScopedQueueIds = scopedQueueIds
            activeScopedQueueLabel = queueScopeLabel
        }
        val cachedVideo = publicVideos.value.firstOrNull { it.id == videoId }
            ?: vaultVideos.value.firstOrNull { it.id == videoId }
        val poolForCached = if (cachedVideo?.isInVault == true) vaultVideos.value else publicVideos.value
        if (cachedVideo != null) {
            val cachedQueue = buildQueueAfter(cachedVideo.id, poolForCached)
            _playerState.value = _playerState.value.copy(
                currentVideo = cachedVideo,
                errorMessage = null,
                upNextQueue = cachedQueue,
                durationMs = cachedVideo.durationMs,
                positionMs = cachedVideo.lastPositionMs,
                abLoopStartMs = null,
                abLoopEndMs = null,
                videoCodec = "",
                audioCodec = "",
                videoFps = 0f,
                activeQueueScopeLabel = activeScopedQueueLabel
            )
        }

        viewModelScope.launch {
            val video = cachedVideo ?: repository.getVideoById(videoId) ?: return@launch
            val currentList = if (video.isInVault) vaultVideos.value else publicVideos.value
            val upNext = buildQueueAfter(video.id, currentList)

            if (_playerState.value.currentVideo?.id != null && _playerState.value.currentVideo?.id != video.id) {
                persistCurrentPlaybackProgress(refreshWidgets = true)
            }
            accumulatedWatchMs = 0L

            val player = getOrCreatePlayer()
            val itemBuilder = MediaItem.Builder()
                .setUri(Uri.parse(video.uriString))
                .setMediaId(video.id.toString())

            video.subtitleUri?.let { subStr ->
                val rawUri = Uri.parse(subStr)
                val preparedUri = SubtitleHelper.prepareSubtitleUri(
                    context = appContext,
                    sourceUri = rawUri,
                    delayMs = settings.value.subtitleDelayMs,
                    videoId = video.id
                ) ?: rawUri
                val mime = if (preparedUri.toString().endsWith(".vtt", true)) {
                    MimeTypes.TEXT_VTT
                } else {
                    MimeTypes.APPLICATION_SUBRIP
                }
                val subConfig = MediaItem.SubtitleConfiguration.Builder(preparedUri)
                    .setMimeType(mime)
                    .setLanguage("ar")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
                itemBuilder.setSubtitleConfigurations(listOf(subConfig))
            }

            player.setMediaItem(itemBuilder.build())
            player.prepare()
            if (settings.value.autoResumeVideos && video.lastPositionMs > 3000L &&
                (video.durationMs <= 0L || video.lastPositionMs < video.durationMs - 8000L)
            ) {
                player.seekTo(video.lastPositionMs)
            }
            player.playWhenReady = !_kidsTimeExpired.value

            _playerState.value = _playerState.value.copy(
                currentVideo = video,
                errorMessage = null,
                upNextQueue = upNext,
                durationMs = video.durationMs,
                abLoopStartMs = null,
                abLoopEndMs = null,
                activeQueueScopeLabel = activeScopedQueueLabel
            )

            chaptersJob?.cancel()
            chaptersJob = viewModelScope.launch {
                repository.observeChapters(video.id).collect { chapters ->
                    _currentChapters.value = chapters
                }
            }

            notesJob?.cancel()
            notesJob = viewModelScope.launch {
                repository.observeNotes(video.id).collect { notes ->
                    _currentNotes.value = notes
                }
            }
        }
    }

    private fun buildQueueAfter(currentId: Long, pool: List<VideoEntity>): List<VideoEntity> {
        val scopedIds = activeScopedQueueIds
        if (!scopedIds.isNullOrEmpty() && currentId in scopedIds) {
            val byId = pool.associateBy { it.id }
            val ordered = scopedIds.mapNotNull { byId[it] }
            val idx = ordered.indexOfFirst { it.id == currentId }
            if (idx >= 0 && ordered.size > 1) {
                return ordered.drop(idx + 1) + ordered.take(idx)
            }
        }
        return pool.filter { it.id != currentId }
    }

    fun playExternalUri(uri: Uri) {
        activeScopedQueueIds = null
        activeScopedQueueLabel = null
        viewModelScope.launch {
            val ids = repository.importPickedVideos(listOf(uri), folderName = "Auto")
            ids.firstOrNull()?.let { openAndPlayVideo(it) }
        }
    }

    fun playNextInQueue(wrapAround: Boolean = true) {
        val next = _playerState.value.upNextQueue.firstOrNull()
        if (next != null) {
            openAndPlayVideo(next.id)
        } else if (wrapAround && _playerState.value.repeatMode == RepeatModeOption.ALL) {
            _playerState.value.currentVideo?.let { openAndPlayVideo(it.id) }
        }
    }

    fun togglePlayPause() {
        val p = exoPlayer ?: return
        if (_kidsTimeExpired.value) return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun seekTo(posMs: Long) {
        val p = exoPlayer ?: return
        val clamped = posMs.coerceIn(0L, p.duration.coerceAtLeast(1L))
        p.seekTo(clamped)
        _playerState.value = _playerState.value.copy(positionMs = clamped)
    }

    fun seekBy(deltaMs: Long) {
        val p = exoPlayer ?: return
        seekTo(p.currentPosition + deltaMs)
    }

    fun setPlaybackSpeed(speed: Float) {
        val p = exoPlayer ?: return
        val safeSpeed = speed.coerceIn(0.25f, 3.0f)
        p.playbackParameters = PlaybackParameters(safeSpeed)
        _playerState.value = _playerState.value.copy(playbackSpeed = safeSpeed)
    }

    fun toggleLoop() {
        val p = exoPlayer ?: return
        val nextRepeat = when (_playerState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.OFF
        }
        p.repeatMode = if (nextRepeat == RepeatModeOption.ONE) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _playerState.value = _playerState.value.copy(
            repeatMode = nextRepeat,
            isLooping = nextRepeat != RepeatModeOption.OFF
        )
    }

    // Real Media3 Multi-Audio Track Switcher
    fun selectAudioTrack(groupIndex: Int, trackIndex: Int) {
        val p = exoPlayer ?: return
        val groups = p.currentTracks.groups
        if (groupIndex !in groups.indices) return
        val group = groups[groupIndex].mediaTrackGroup
        val params = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
            .setOverrideForType(TrackSelectionOverride(group, trackIndex))
            .build()
        p.trackSelectionParameters = params
    }

    // Real Media3 Subtitle Track Switcher & Disabler
    fun selectSubtitleTrack(groupIndex: Int, trackIndex: Int) {
        val p = exoPlayer ?: return
        val groups = p.currentTracks.groups
        if (groupIndex !in groups.indices) return
        val group = groups[groupIndex].mediaTrackGroup
        val params = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .setOverrideForType(TrackSelectionOverride(group, trackIndex))
            .build()
        p.trackSelectionParameters = params
        viewModelScope.launch { prefs.updateSubtitleSettings(enabled = true) }
    }

    fun disableEmbeddedSubtitles() {
        val p = exoPlayer ?: return
        val params = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        p.trackSelectionParameters = params
        viewModelScope.launch { prefs.updateSubtitleSettings(enabled = false) }
    }

    fun setMaxQualityConstraint(label: String, maxBitrate: Int) {
        val p = exoPlayer ?: return
        val s = settings.value
        val net = _networkTelemetry.value
        val effectiveBitrate = when {
            s.dataSaverCellular && net.isCellular && (maxBitrate <= 0 || maxBitrate > 2_500_000) -> 2_500_000
            s.wifiOnly4K && !net.isWifi && (maxBitrate <= 0 || maxBitrate > 6_000_000) -> 6_000_000
            else -> maxBitrate
        }
        val builder = p.trackSelectionParameters.buildUpon()
        if (effectiveBitrate <= 0) {
            builder.clearVideoSizeConstraints().setMaxVideoBitrate(Int.MAX_VALUE)
        } else {
            builder.setMaxVideoBitrate(effectiveBitrate)
        }
        p.trackSelectionParameters = builder.build()
        _playerState.value = _playerState.value.copy(selectedQualityLabel = label)
    }

    fun attachExternalSubtitle(subUri: Uri) {
        val current = _playerState.value.currentVideo ?: return
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    subUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) {}
            repository.setSubtitleUri(current.id, subUri.toString())
            val pos = exoPlayer?.currentPosition ?: 0L
            reloadCurrentSubtitle(current.id, subUri, settings.value.subtitleDelayMs, pos)
            showToast("Subtitles loaded (UTF-8 / Arabic ready)")
        }
    }

    fun applySubtitleDelayAndReload(delayMs: Long) {
        viewModelScope.launch {
            prefs.updateSubtitleSettings(delayMs = delayMs)
            val current = _playerState.value.currentVideo ?: return@launch
            val subStr = current.subtitleUri ?: return@launch
            val pos = exoPlayer?.currentPosition ?: 0L
            reloadCurrentSubtitle(current.id, Uri.parse(subStr), delayMs, pos)
        }
    }

    private suspend fun reloadCurrentSubtitle(videoId: Long, rawUri: Uri, delayMs: Long, resumePosMs: Long) {
        val p = exoPlayer ?: return
        val currentItem = p.currentMediaItem ?: return
        val preparedUri = SubtitleHelper.prepareSubtitleUri(appContext, rawUri, delayMs, videoId) ?: rawUri
        val mime = if (preparedUri.toString().endsWith(".vtt", true)) {
            MimeTypes.TEXT_VTT
        } else {
            MimeTypes.APPLICATION_SUBRIP
        }
        val subConfig = MediaItem.SubtitleConfiguration.Builder(preparedUri)
            .setMimeType(mime)
            .setLanguage("ar")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()
        val wasPlaying = p.isPlaying
        val updatedItem = currentItem.buildUpon()
            .setSubtitleConfigurations(listOf(subConfig))
            .build()
        p.setMediaItem(updatedItem, resumePosMs)
        p.prepare()
        p.playWhenReady = wasPlaying
    }

    // Sleep Timer (0 = Off, -1 = End of Video, >0 = Minutes)
    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        when {
            minutes == 0 -> {
                _playerState.value = _playerState.value.copy(
                    sleepTimerRemainingSec = null,
                    sleepAfterCurrentVideo = false
                )
            }
            minutes < 0 -> {
                _playerState.value = _playerState.value.copy(
                    sleepTimerRemainingSec = null,
                    sleepAfterCurrentVideo = true
                )
            }
            else -> {
                val totalSec = minutes * 60
                _playerState.value = _playerState.value.copy(
                    sleepTimerRemainingSec = totalSec,
                    sleepAfterCurrentVideo = false
                )
                sleepTimerJob = viewModelScope.launch {
                    var rem = totalSec
                    while (rem > 0) {
                        delay(1000L)
                        rem--
                        _playerState.value = _playerState.value.copy(sleepTimerRemainingSec = rem)
                    }
                    exoPlayer?.pause()
                    _playerState.value = _playerState.value.copy(
                        sleepTimerRemainingSec = null,
                        statusMessage = "Sleep timer finished — paused"
                    )
                }
            }
        }
    }

    // A-B Segment Loop
    fun setAbPointA() {
        val pos = exoPlayer?.currentPosition ?: _playerState.value.positionMs
        _playerState.value = _playerState.value.copy(
            abLoopStartMs = pos,
            abLoopEndMs = _playerState.value.abLoopEndMs?.takeIf { it > pos }
        )
    }

    fun setAbPointB() {
        val pos = exoPlayer?.currentPosition ?: _playerState.value.positionMs
        val start = _playerState.value.abLoopStartMs ?: 0L
        if (pos > start + 500L) {
            _playerState.value = _playerState.value.copy(
                abLoopStartMs = start,
                abLoopEndMs = pos
            )
            exoPlayer?.seekTo(start)
        }
    }

    fun clearAbLoop() {
        _playerState.value = _playerState.value.copy(abLoopStartMs = null, abLoopEndMs = null)
    }

    // Audio-Only / Background Mode
    fun toggleAudioOnlyMode() {
        val next = !_playerState.value.audioOnlyMode
        val p = exoPlayer
        if (p != null) {
            p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, next)
                .build()
        }
        if (next) {
            SvideoPlaybackBridge.startServiceIfNeeded(appContext)
        } else if (!settings.value.backgroundPlayback) {
            SvideoPlaybackBridge.stopServiceIfRunning(appContext)
        }
        _playerState.value = _playerState.value.copy(audioOnlyMode = next)
    }

    // Real Frame Screenshot to Pictures/SVIDEO
    fun captureCurrentFrame() {
        val video = _playerState.value.currentVideo ?: return
        val pos = exoPlayer?.currentPosition ?: _playerState.value.positionMs
        viewModelScope.launch {
            val saved = M3uAndFrameHelper.captureVideoFrameToGallery(appContext, video.uriString, pos)
            showToast(if (saved) "Screenshot saved to Pictures/SVIDEO" else "Could not capture frame from this stream")
        }
    }

    fun showToast(msg: String) {
        _playerState.value = _playerState.value.copy(statusMessage = msg)
    }

    fun clearStatusToast() {
        _playerState.value = _playerState.value.copy(statusMessage = null)
    }

    fun onLeavePlayer() {
        persistCurrentPlaybackProgress(refreshWidgets = true)
        if (!settings.value.backgroundPlayback && !_playerState.value.audioOnlyMode) {
            exoPlayer?.pause()
            SvideoPlaybackBridge.stopServiceIfRunning(appContext)
        } else if (exoPlayer?.isPlaying == true) {
            SvideoPlaybackBridge.startServiceIfNeeded(appContext)
        }
    }

    fun stopPlaybackAndBackgroundService() {
        persistCurrentPlaybackProgress(refreshWidgets = true)
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        unregisterShakeSensor()
        SvideoPlaybackBridge.stopPlayback(appContext)
        _playerState.value = _playerState.value.copy(
            isPlaying = false,
            isBuffering = false,
            sleepTimerRemainingSec = null,
            sleepAfterCurrentVideo = false
        )
    }

    fun persistCurrentPlaybackProgress(refreshWidgets: Boolean = true) {
        val vid = _playerState.value.currentVideo ?: return
        val p = exoPlayer ?: return
        val pos = p.currentPosition.coerceAtLeast(0L)
        val dur = p.duration.coerceAtLeast(vid.durationMs)
        val watched = accumulatedWatchMs + if (sessionPlayStartElapsed > 0L) {
            (SystemClock.elapsedRealtime() - sessionPlayStartElapsed)
        } else 0L
        accumulatedWatchMs = 0L
        if (sessionPlayStartElapsed > 0L) {
            sessionPlayStartElapsed = SystemClock.elapsedRealtime()
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.savePlaybackProgress(vid.id, pos, dur, watched, refreshWidgets = refreshWidgets)
        }
    }

    fun importLocalVideos(
        uris: List<Uri>,
        folderName: String = "Auto",
        inVault: Boolean = false,
        onImportedFirst: ((Long) -> Unit)? = null
    ) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val ids = repository.importPickedVideos(uris, folderName = folderName, inVault = inVault)
            ids.firstOrNull()?.let { firstId -> onImportedFirst?.invoke(firstId) }
        }
    }

    fun importFolderTree(treeUri: Uri) {
        viewModelScope.launch {
            repository.importFolderTree(treeUri)
        }
    }

    fun refreshLinkedFolders() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.refreshLinkedFolders()
        }
    }

    fun importM3uPlaylist(uri: Uri, onImportedFirst: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            val ids = repository.importM3uPlaylist(uri)
            ids.firstOrNull()?.let { firstId -> onImportedFirst?.invoke(firstId) }
        }
    }

    fun addStreamUrl(url: String, title: String, onAdded: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            val id = repository.addStreamUrl(url, title)
            if (id != null) onAdded?.invoke(id)
        }
    }

    fun toggleFavorite(video: VideoEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(video.id, !video.isFavorite)
            if (_playerState.value.currentVideo?.id == video.id) {
                _playerState.value = _playerState.value.copy(
                    currentVideo = video.copy(isFavorite = !video.isFavorite)
                )
            }
        }
    }

    fun moveVideoToVault(videoId: Long, inVault: Boolean) {
        viewModelScope.launch {
            repository.setInVault(videoId, inVault)
        }
    }

    fun deleteVideo(videoId: Long) {
        viewModelScope.launch {
            repository.deleteVideo(videoId)
        }
    }

    fun deleteFolder(folderId: Long) {
        viewModelScope.launch {
            repository.deleteFolder(folderId)
        }
    }

    fun createPlaylist(name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name, description) }
    }

    fun renamePlaylist(playlistId: Long, name: String, description: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.renamePlaylist(playlistId, name, description) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun addVideoToPlaylist(playlistId: Long, videoId: Long) {
        viewModelScope.launch { repository.addVideoToPlaylist(playlistId, videoId) }
    }

    fun removeVideoFromPlaylist(playlistId: Long, videoId: Long) {
        viewModelScope.launch { repository.removeVideoFromPlaylist(playlistId, videoId) }
    }

    fun addChapterAtCurrentPosition(title: String) {
        val vid = _playerState.value.currentVideo ?: return
        val pos = exoPlayer?.currentPosition ?: _playerState.value.positionMs
        viewModelScope.launch {
            repository.addChapter(vid.id, title.ifBlank { "Bookmark" }, pos)
        }
    }

    fun addVideoNote(text: String) {
        val vid = _playerState.value.currentVideo ?: return
        if (text.isBlank()) return
        val pos = exoPlayer?.currentPosition ?: _playerState.value.positionMs
        viewModelScope.launch {
            repository.addVideoNote(vid.id, text, pos)
        }
    }

    fun deleteVideoNote(noteId: Long) {
        viewModelScope.launch {
            repository.deleteVideoNote(noteId)
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch { repository.clearWatchHistory() }
    }

    // Equalizer & DSP actions
    fun setEqEnabled(enabled: Boolean) {
        audioFx.setEnabled(enabled)
        viewModelScope.launch { prefs.updateEqSettings(enabled = enabled) }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val csv = audioFx.setBandLevel(bandIndex, levelMb)
        viewModelScope.launch { prefs.updateEqSettings(bandLevels = csv) }
    }

    fun applyEqPreset(presetIndex: Int) {
        val csv = audioFx.applyPreset(presetIndex)
        viewModelScope.launch { prefs.updateEqSettings(presetIndex = presetIndex, bandLevels = csv) }
    }

    fun setBassBoost(strength: Int) {
        audioFx.setBassBoost(strength)
        viewModelScope.launch { prefs.updateEqSettings(bassBoost = strength) }
    }

    fun setLoudnessGain(gainMb: Int) {
        audioFx.setLoudnessGain(gainMb)
        viewModelScope.launch { prefs.updateEqSettings(loudnessGain = gainMb) }
    }

    fun setAudioSyncDelay(delayMs: Long) {
        viewModelScope.launch { prefs.updateEqSettings(audioSyncDelayMs = delayMs) }
    }

    // Vault & Security actions
    fun refreshIntegrityAndHardware() {
        viewModelScope.launch(Dispatchers.Default) {
            _integritySnapshot.value = RuntimeShield.verify(appContext, forceRefresh = true)
            _hardwareReport.value = DeviceCapabilityEngine.inspectDevice(appContext)
            _networkTelemetry.value = DeviceCapabilityEngine.inspectNetwork(appContext)
            _storageTelemetry.value = DeviceCapabilityEngine.inspectStorage(appContext)
        }
    }

    fun refreshNetworkAndStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            _networkTelemetry.value = DeviceCapabilityEngine.inspectNetwork(appContext)
            _storageTelemetry.value = DeviceCapabilityEngine.inspectStorage(appContext)
        }
    }

    fun setupVaultPin(pin: String): Boolean {
        if (pin.length !in 4..6 || !pin.all { it.isDigit() }) return false
        val integrity = RuntimeShield.verify(appContext, forceRefresh = true)
        _integritySnapshot.value = integrity
        if (!integrity.vaultPermitted) return false
        val hash = VaultCryptoEngine.hashPin(pin)
        viewModelScope.launch { prefs.setVaultPinHash(hash) }
        _vaultUnlocked.value = true
        return true
    }

    fun unlockVault(pin: String): Boolean {
        val stored = settings.value.vaultPinHash
        if (stored.isBlank()) return false
        val ok = VaultCryptoEngine.verifyPin(appContext, pin, stored)
        _vaultUnlocked.value = ok
        return ok
    }

    fun unlockVaultByBiometric(): Boolean {
        val integrity = RuntimeShield.verify(appContext, forceRefresh = true)
        _integritySnapshot.value = integrity
        if (!integrity.vaultPermitted) return false
        _vaultUnlocked.value = true
        return true
    }

    fun lockVault() {
        _vaultUnlocked.value = false
    }

    // Benchmark
    fun runHardwareBenchmark() {
        if (_isBenchmarking.value) return
        viewModelScope.launch {
            _isBenchmarking.value = true
            _hardwareReport.value = withContext(Dispatchers.Default) {
                DeviceCapabilityEngine.inspectDevice(appContext)
            }
            _benchmarkResult.value = DeviceCapabilityEngine.runRealDeviceBenchmark(appContext)
            _isBenchmarking.value = false
        }
    }

    fun refreshOutputRoutes() {
        viewModelScope.launch(Dispatchers.Default) {
            _outputRoutes.value = CastAndRouteHelper.discoverActiveRoutes(appContext)
        }
    }

    // Preference helpers
    fun setLanguage(lang: AppLanguage) { viewModelScope.launch { prefs.setLanguage(lang) } }
    fun setThemePalette(palette: ThemePalette) { viewModelScope.launch { prefs.setThemePalette(palette) } }
    fun setThemeMode(mode: ThemeMode) { viewModelScope.launch { prefs.setThemeMode(mode) } }
    fun setDynamicColor(enabled: Boolean) { viewModelScope.launch { prefs.setDynamicColor(enabled) } }
    fun setContrastLevel(level: Int) { viewModelScope.launch { prefs.setContrastLevel(level) } }
    fun setStyleTone(tone: String) { viewModelScope.launch { prefs.setStyleTone(tone) } }
    fun setWavyProgress(enabled: Boolean) { viewModelScope.launch { prefs.setWavyProgress(enabled) } }
    fun setPlayerTint(enabled: Boolean) { viewModelScope.launch { prefs.setPlayerTint(enabled) } }
    fun dismissOnboarding() { viewModelScope.launch { prefs.setOnboardingCompleted(true) } }

    override fun onCleared() {
        persistCurrentPlaybackProgress(refreshWidgets = true)
        progressJob?.cancel()
        chaptersJob?.cancel()
        notesJob?.cancel()
        kidsTimerJob?.cancel()
        sleepTimerJob?.cancel()
        unregisterShakeSensor()
        audioFx.release()
        if (exoPlayer?.isPlaying != true && !settings.value.backgroundPlayback) {
            SvideoPlaybackBridge.releasePlayer(appContext)
        }
        exoPlayer = null
        listenerAttached = false
        super.onCleared()
    }
}
