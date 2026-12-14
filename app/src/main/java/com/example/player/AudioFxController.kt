package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class EqBandInfo(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int
)

data class AudioFxState(
    val isHardwareSupported: Boolean = false,
    val isEnabled: Boolean = true,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bands: List<EqBandInfo> = emptyList(),
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = 0,
    val bassBoostSupported: Boolean = false,
    val bassBoostStrength: Int = 0, // 0..1000
    val loudnessSupported: Boolean = false,
    val loudnessGainMb: Int = 0 // 0..1500
)

/**
 * Real Android AudioEffect controller attached to ExoPlayer's active audioSessionId.
 * Queries real DSP band frequencies, min/max gain ranges, and hardware support.
 */
class AudioFxController {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = 0

    private val _state = MutableStateFlow(AudioFxState())
    val state: StateFlow<AudioFxState> = _state.asStateFlow()

    fun attachToSession(
        audioSessionId: Int,
        enabled: Boolean,
        savedBandLevelsCsv: String,
        savedPresetIdx: Int,
        savedBassStrength: Int,
        savedLoudnessMb: Int
    ) {
        if (audioSessionId == 0) return
        if (attachedSessionId == audioSessionId && equalizer != null) {
            setEnabled(enabled)
            return
        }

        release()
        attachedSessionId = audioSessionId

        var eqSupported = false
        val bands = mutableListOf<EqBandInfo>()
        val presets = mutableListOf<String>()
        var minMb = -1500
        var maxMb = 1500

        try {
            val eq = Equalizer(0, audioSessionId)
            eq.enabled = enabled
            equalizer = eq
            eqSupported = true

            val range = eq.bandLevelRange
            if (range != null && range.size == 2) {
                minMb = range[0].toInt()
                maxMb = range[1].toInt()
            }

            val numPresets = eq.numberOfPresets.toInt()
            for (i in 0 until numPresets) {
                presets.add(eq.getPresetName(i.toShort()))
            }

            val parsedSaved = savedBandLevelsCsv.split(",")
                .mapNotNull { it.trim().toIntOrNull() }

            val numBands = eq.numberOfBands.toInt()
            if (parsedSaved.size == numBands) {
                for (b in 0 until numBands) {
                    val clamped = parsedSaved[b].coerceIn(minMb, maxMb)
                    eq.setBandLevel(b.toShort(), clamped.toShort())
                }
            } else if (savedPresetIdx in 0 until numPresets) {
                eq.usePreset(savedPresetIdx.toShort())
            }

            for (b in 0 until numBands) {
                val freqHz = eq.getCenterFreq(b.toShort()) / 1000
                val label = if (freqHz >= 1000) "${freqHz / 1000}kHz" else "${freqHz}Hz"
                bands.add(
                    EqBandInfo(
                        index = b,
                        centerFreqHz = freqHz,
                        label = label,
                        levelMb = eq.getBandLevel(b.toShort()).toInt()
                    )
                )
            }
        } catch (_: Throwable) {
            eqSupported = false
        }

        var bassSupported = false
        var actualBass = 0
        try {
            val bb = BassBoost(0, audioSessionId)
            bassSupported = bb.strengthSupported
            bb.enabled = enabled && bassSupported
            if (bassSupported) {
                val target = savedBassStrength.coerceIn(0, 1000).toShort()
                bb.setStrength(target)
                actualBass = bb.roundedStrength.toInt()
            }
            bassBoost = bb
        } catch (_: Throwable) {
            bassSupported = false
        }

        var loudSupported = false
        var actualLoud = 0
        try {
            val le = LoudnessEnhancer(audioSessionId)
            le.enabled = enabled && savedLoudnessMb > 0
            le.setTargetGain(savedLoudnessMb.coerceIn(0, 1500))
            loudSupported = true
            actualLoud = savedLoudnessMb.coerceIn(0, 1500)
            loudnessEnhancer = le
        } catch (_: Throwable) {
            loudSupported = false
        }

        _state.value = AudioFxState(
            isHardwareSupported = eqSupported,
            isEnabled = enabled,
            minLevelMb = minMb,
            maxLevelMb = maxMb,
            bands = bands,
            presets = presets,
            selectedPresetIndex = savedPresetIdx.coerceIn(0, (presets.size - 1).coerceAtLeast(0)),
            bassBoostSupported = bassSupported,
            bassBoostStrength = actualBass,
            loudnessSupported = loudSupported,
            loudnessGainMb = actualLoud
        )
    }

    fun setEnabled(enabled: Boolean) {
        try { equalizer?.enabled = enabled } catch (_: Throwable) {}
        try { bassBoost?.enabled = enabled && _state.value.bassBoostSupported } catch (_: Throwable) {}
        try { loudnessEnhancer?.enabled = enabled && _state.value.loudnessGainMb > 0 } catch (_: Throwable) {}
        _state.value = _state.value.copy(isEnabled = enabled)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int): String {
        val current = _state.value
        val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
        try {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        } catch (_: Throwable) {}

        val updatedBands = current.bands.map {
            if (it.index == bandIndex) it.copy(levelMb = clamped) else it
        }
        _state.value = current.copy(bands = updatedBands)
        return updatedBands.joinToString(",") { it.levelMb.toString() }
    }

    fun applyPreset(presetIndex: Int): String {
        val eq = equalizer ?: return ""
        return try {
            val count = eq.numberOfPresets.toInt()
            if (presetIndex in 0 until count) {
                eq.usePreset(presetIndex.toShort())
                val updated = _state.value.bands.map { band ->
                    band.copy(levelMb = eq.getBandLevel(band.index.toShort()).toInt())
                }
                _state.value = _state.value.copy(
                    bands = updated,
                    selectedPresetIndex = presetIndex
                )
                updated.joinToString(",") { it.levelMb.toString() }
            } else ""
        } catch (_: Throwable) {
            ""
        }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        try {
            bassBoost?.let {
                if (it.strengthSupported) {
                    it.setStrength(clamped.toShort())
                }
            }
        } catch (_: Throwable) {}
        _state.value = _state.value.copy(bassBoostStrength = clamped)
    }

    fun setLoudnessGain(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1500)
        try {
            loudnessEnhancer?.let {
                it.setTargetGain(clamped)
                it.enabled = _state.value.isEnabled && clamped > 0
            }
        } catch (_: Throwable) {}
        _state.value = _state.value.copy(loudnessGainMb = clamped)
    }

    fun release() {
        try { equalizer?.release() } catch (_: Throwable) {}
        try { bassBoost?.release() } catch (_: Throwable) {}
        try { loudnessEnhancer?.release() } catch (_: Throwable) {}
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
        attachedSessionId = 0
    }
}
