package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "svideo_prefs")

enum class AppLanguage(val code: String, val label: String, val isRtl: Boolean) {
    AR_DARIJA("ar_darija", "الدارجة المغربية", true),
    AR_STANDARD("ar_standard", "العربية الفصحى", true),
    EN("en", "English", false),
    FR("fr", "Français", false)
}

enum class ThemePalette(val id: String) {
    MONET("monet"),
    ATLAS("atlas"),
    MEDITERRANEAN("mediterranean"),
    SAHARA("sahara"),
    OASIS("oasis"),
    MIDNIGHT("midnight")
}

enum class ThemeMode(val id: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark")
}

data class SvideoSettings(
    val language: AppLanguage = AppLanguage.AR_DARIJA,
    val themePalette: ThemePalette = ThemePalette.ATLAS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = true,
    val contrastLevel: Int = 1, // 0=Standard, 1=Medium, 2=High
    val styleTone: String = "Tonal", // Tonal, Vibrant, Expressive, Spritz
    val wavyProgressBar: Boolean = true,
    val playerControlsTinting: Boolean = true,

    // Playback & Gestures
    val swipeForVolume: Boolean = true,
    val swipeForBrightness: Boolean = true,
    val doubleTapSeekSeconds: Int = 10,
    val pinchToZoom: Boolean = true,
    val horizontalSwipeSeek: Boolean = true,
    val kidLockDefault: Boolean = false,
    val shakeToPause: Boolean = false,
    val autoResumeVideos: Boolean = true,
    val autoPlayNext: Boolean = true,
    val backgroundPlayback: Boolean = true,
    val pipAutoEnter: Boolean = true,
    val decoderMode: String = "HW", // HW, HW+, SW
    val dataSaverCellular: Boolean = false,
    val wifiOnly4K: Boolean = true,
    val maxStreamQuality: String = "Auto",

    // Subtitles
    val subtitlesEnabled: Boolean = true,
    val subtitleFontSizeSp: Int = 18,
    val subtitleFontStyle: String = "Sans", // Sans, Serif, Mono
    val subtitleColorIndex: Int = 0,
    val subtitleBgOpacity: Float = 0.65f,
    val subtitlePosition: String = "Bottom", // Bottom, Top
    val subtitleDelayMs: Long = 0L,

    // Equalizer & Audio
    val eqEnabled: Boolean = true,
    val eqPresetIndex: Int = 0,
    val eqBandLevels: String = "", // comma-separated millibels
    val bassBoostStrength: Int = 400, // 0..1000
    val loudnessGainMb: Int = 0, // 0..1500
    val audioSyncDelayMs: Long = 0L,

    // Kids Space
    val kidsModeEnabled: Boolean = false,
    val kidsAgeFilter: String = "6-9", // "3-5", "6-9", "10-12"
    val kidsTimerMinutes: Int = 45,
    val kidsTimerEnabled: Boolean = false,

    // Vault & Onboarding
    val vaultPinHash: String = "",
    val onboardingCompleted: Boolean = false
)

class AppPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val CONTRAST_LEVEL = intPreferencesKey("contrast_level")
        val STYLE_TONE = stringPreferencesKey("style_tone")
        val WAVY_PROGRESS = booleanPreferencesKey("wavy_progress")
        val PLAYER_TINT = booleanPreferencesKey("player_tint")

        val SWIPE_VOLUME = booleanPreferencesKey("swipe_volume")
        val SWIPE_BRIGHTNESS = booleanPreferencesKey("swipe_brightness")
        val DOUBLE_TAP_SEC = intPreferencesKey("double_tap_sec")
        val PINCH_ZOOM = booleanPreferencesKey("pinch_zoom")
        val HORIZ_SEEK = booleanPreferencesKey("horiz_seek")
        val KID_LOCK_DEFAULT = booleanPreferencesKey("kid_lock_default")
        val SHAKE_TO_PAUSE = booleanPreferencesKey("shake_to_pause")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
        val PIP_AUTO = booleanPreferencesKey("pip_auto")
        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val WIFI_ONLY_4K = booleanPreferencesKey("wifi_only_4k")
        val MAX_STREAM_QUALITY = stringPreferencesKey("max_stream_quality")

        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        val SUBTITLE_FONT_SP = intPreferencesKey("subtitle_font_sp")
        val SUBTITLE_FONT_STYLE = stringPreferencesKey("subtitle_font_style")
        val SUBTITLE_COLOR_IDX = intPreferencesKey("subtitle_color_idx")
        val SUBTITLE_BG_OPACITY = floatPreferencesKey("subtitle_bg_opacity")
        val SUBTITLE_POSITION = stringPreferencesKey("subtitle_position")
        val SUBTITLE_DELAY_MS = intPreferencesKey("subtitle_delay_ms")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET_IDX = intPreferencesKey("eq_preset_idx")
        val EQ_BAND_LEVELS = stringPreferencesKey("eq_band_levels")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val LOUDNESS_GAIN = intPreferencesKey("loudness_gain")
        val AUDIO_SYNC_DELAY_MS = intPreferencesKey("audio_sync_delay_ms")

        val KIDS_MODE = booleanPreferencesKey("kids_mode")
        val KIDS_AGE = stringPreferencesKey("kids_age")
        val KIDS_TIMER_MIN = intPreferencesKey("kids_timer_min")
        val KIDS_TIMER_ENABLED = booleanPreferencesKey("kids_timer_enabled")

        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val settingsFlow: Flow<SvideoSettings> = context.dataStore.data.map { p ->
        SvideoSettings(
            language = AppLanguage.entries.firstOrNull { it.code == p[Keys.LANGUAGE] } ?: AppLanguage.AR_DARIJA,
            themePalette = ThemePalette.entries.firstOrNull { it.id == p[Keys.THEME_PALETTE] } ?: ThemePalette.ATLAS,
            themeMode = ThemeMode.entries.firstOrNull { it.id == p[Keys.THEME_MODE] } ?: ThemeMode.SYSTEM,
            dynamicColorEnabled = p[Keys.DYNAMIC_COLOR] ?: true,
            contrastLevel = p[Keys.CONTRAST_LEVEL] ?: 1,
            styleTone = p[Keys.STYLE_TONE] ?: "Tonal",
            wavyProgressBar = p[Keys.WAVY_PROGRESS] ?: true,
            playerControlsTinting = p[Keys.PLAYER_TINT] ?: true,
            swipeForVolume = p[Keys.SWIPE_VOLUME] ?: true,
            swipeForBrightness = p[Keys.SWIPE_BRIGHTNESS] ?: true,
            doubleTapSeekSeconds = p[Keys.DOUBLE_TAP_SEC] ?: 10,
            pinchToZoom = p[Keys.PINCH_ZOOM] ?: true,
            horizontalSwipeSeek = p[Keys.HORIZ_SEEK] ?: true,
            kidLockDefault = p[Keys.KID_LOCK_DEFAULT] ?: false,
            shakeToPause = p[Keys.SHAKE_TO_PAUSE] ?: false,
            autoResumeVideos = p[Keys.AUTO_RESUME] ?: true,
            autoPlayNext = p[Keys.AUTO_PLAY_NEXT] ?: true,
            backgroundPlayback = p[Keys.BACKGROUND_PLAY] ?: true,
            pipAutoEnter = p[Keys.PIP_AUTO] ?: true,
            decoderMode = p[Keys.DECODER_MODE] ?: "HW",
            dataSaverCellular = p[Keys.DATA_SAVER] ?: false,
            wifiOnly4K = p[Keys.WIFI_ONLY_4K] ?: true,
            maxStreamQuality = p[Keys.MAX_STREAM_QUALITY] ?: "Auto",
            subtitlesEnabled = p[Keys.SUBTITLES_ENABLED] ?: true,
            subtitleFontSizeSp = p[Keys.SUBTITLE_FONT_SP] ?: 18,
            subtitleFontStyle = p[Keys.SUBTITLE_FONT_STYLE] ?: "Sans",
            subtitleColorIndex = p[Keys.SUBTITLE_COLOR_IDX] ?: 0,
            subtitleBgOpacity = p[Keys.SUBTITLE_BG_OPACITY] ?: 0.65f,
            subtitlePosition = p[Keys.SUBTITLE_POSITION] ?: "Bottom",
            subtitleDelayMs = (p[Keys.SUBTITLE_DELAY_MS] ?: 0).toLong(),
            eqEnabled = p[Keys.EQ_ENABLED] ?: true,
            eqPresetIndex = p[Keys.EQ_PRESET_IDX] ?: 0,
            eqBandLevels = p[Keys.EQ_BAND_LEVELS] ?: "",
            bassBoostStrength = p[Keys.BASS_BOOST] ?: 400,
            loudnessGainMb = p[Keys.LOUDNESS_GAIN] ?: 0,
            audioSyncDelayMs = (p[Keys.AUDIO_SYNC_DELAY_MS] ?: 0).toLong(),
            kidsModeEnabled = p[Keys.KIDS_MODE] ?: false,
            kidsAgeFilter = p[Keys.KIDS_AGE] ?: "6-9",
            kidsTimerMinutes = p[Keys.KIDS_TIMER_MIN] ?: 45,
            kidsTimerEnabled = p[Keys.KIDS_TIMER_ENABLED] ?: false,
            vaultPinHash = p[Keys.VAULT_PIN_HASH] ?: "",
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun setLanguage(lang: AppLanguage) = context.dataStore.edit { it[Keys.LANGUAGE] = lang.code }
    suspend fun setThemePalette(palette: ThemePalette) = context.dataStore.edit { it[Keys.THEME_PALETTE] = palette.id }
    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME_MODE] = mode.id }
    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    suspend fun setContrastLevel(level: Int) = context.dataStore.edit { it[Keys.CONTRAST_LEVEL] = level }
    suspend fun setStyleTone(tone: String) = context.dataStore.edit { it[Keys.STYLE_TONE] = tone }
    suspend fun setWavyProgress(enabled: Boolean) = context.dataStore.edit { it[Keys.WAVY_PROGRESS] = enabled }
    suspend fun setPlayerTint(enabled: Boolean) = context.dataStore.edit { it[Keys.PLAYER_TINT] = enabled }

    suspend fun updateGestureSettings(
        swipeVolume: Boolean? = null,
        swipeBrightness: Boolean? = null,
        doubleTapSec: Int? = null,
        pinchZoom: Boolean? = null,
        horizSeek: Boolean? = null,
        kidLockDefault: Boolean? = null,
        shakeToPause: Boolean? = null,
        autoResume: Boolean? = null,
        autoPlayNext: Boolean? = null,
        backgroundPlay: Boolean? = null,
        pipAuto: Boolean? = null,
        decoderMode: String? = null
    ) {
        context.dataStore.edit { prefs ->
            swipeVolume?.let { prefs[Keys.SWIPE_VOLUME] = it }
            swipeBrightness?.let { prefs[Keys.SWIPE_BRIGHTNESS] = it }
            doubleTapSec?.let { prefs[Keys.DOUBLE_TAP_SEC] = it }
            pinchZoom?.let { prefs[Keys.PINCH_ZOOM] = it }
            horizSeek?.let { prefs[Keys.HORIZ_SEEK] = it }
            kidLockDefault?.let { prefs[Keys.KID_LOCK_DEFAULT] = it }
            shakeToPause?.let { prefs[Keys.SHAKE_TO_PAUSE] = it }
            autoResume?.let { prefs[Keys.AUTO_RESUME] = it }
            autoPlayNext?.let { prefs[Keys.AUTO_PLAY_NEXT] = it }
            backgroundPlay?.let { prefs[Keys.BACKGROUND_PLAY] = it }
            pipAuto?.let { prefs[Keys.PIP_AUTO] = it }
            decoderMode?.let { prefs[Keys.DECODER_MODE] = it }
        }
    }

    suspend fun updateStreamSettings(
        dataSaver: Boolean? = null,
        wifiOnly4K: Boolean? = null,
        maxQuality: String? = null
    ) {
        context.dataStore.edit { prefs ->
            dataSaver?.let { prefs[Keys.DATA_SAVER] = it }
            wifiOnly4K?.let { prefs[Keys.WIFI_ONLY_4K] = it }
            maxQuality?.let { prefs[Keys.MAX_STREAM_QUALITY] = it }
        }
    }

    suspend fun updateSubtitleSettings(
        enabled: Boolean? = null,
        fontSizeSp: Int? = null,
        fontStyle: String? = null,
        colorIndex: Int? = null,
        bgOpacity: Float? = null,
        position: String? = null,
        delayMs: Long? = null
    ) {
        context.dataStore.edit { prefs ->
            enabled?.let { prefs[Keys.SUBTITLES_ENABLED] = it }
            fontSizeSp?.let { prefs[Keys.SUBTITLE_FONT_SP] = it }
            fontStyle?.let { prefs[Keys.SUBTITLE_FONT_STYLE] = it }
            colorIndex?.let { prefs[Keys.SUBTITLE_COLOR_IDX] = it }
            bgOpacity?.let { prefs[Keys.SUBTITLE_BG_OPACITY] = it }
            position?.let { prefs[Keys.SUBTITLE_POSITION] = it }
            delayMs?.let { prefs[Keys.SUBTITLE_DELAY_MS] = it.toInt() }
        }
    }

    suspend fun updateEqSettings(
        enabled: Boolean? = null,
        presetIndex: Int? = null,
        bandLevels: String? = null,
        bassBoost: Int? = null,
        loudnessGain: Int? = null,
        audioSyncDelayMs: Long? = null
    ) {
        context.dataStore.edit { prefs ->
            enabled?.let { prefs[Keys.EQ_ENABLED] = it }
            presetIndex?.let { prefs[Keys.EQ_PRESET_IDX] = it }
            bandLevels?.let { prefs[Keys.EQ_BAND_LEVELS] = it }
            bassBoost?.let { prefs[Keys.BASS_BOOST] = it }
            loudnessGain?.let { prefs[Keys.LOUDNESS_GAIN] = it }
            audioSyncDelayMs?.let { prefs[Keys.AUDIO_SYNC_DELAY_MS] = it.toInt() }
        }
    }

    suspend fun updateKidsSettings(
        enabled: Boolean? = null,
        ageFilter: String? = null,
        timerMinutes: Int? = null,
        timerEnabled: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            enabled?.let { prefs[Keys.KIDS_MODE] = it }
            ageFilter?.let { prefs[Keys.KIDS_AGE] = it }
            timerMinutes?.let { prefs[Keys.KIDS_TIMER_MIN] = it }
            timerEnabled?.let { prefs[Keys.KIDS_TIMER_ENABLED] = it }
        }
    }

    suspend fun setVaultPinHash(hash: String) = context.dataStore.edit {
        it[Keys.VAULT_PIN_HASH] = hash
    }

    suspend fun setOnboardingCompleted(done: Boolean) = context.dataStore.edit {
        it[Keys.ONBOARDING_COMPLETED] = done
    }
}
