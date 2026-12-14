package com.example.player

import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.example.hardware.AdaptivePlaybackProfile

/**
 * Shared process-local ExoPlayer holder connecting MainViewModel and SvideoPlaybackService
 * so lockscreen/background MediaSession controls and live AudioFX work seamlessly with zero bind lag.
 */
@OptIn(UnstableApi::class)
object SvideoPlaybackBridge {

    @Volatile
    private var sharedPlayer: ExoPlayer? = null

    @Volatile
    private var serviceActive: Boolean = false

    @Synchronized
    fun getOrCreatePlayer(
        context: Context,
        profile: AdaptivePlaybackProfile,
        decoderMode: String
    ): ExoPlayer {
        sharedPlayer?.let { return it }
        val appContext = context.applicationContext

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                profile.minBufferMs,
                profile.maxBufferMs,
                profile.bufferForPlaybackMs,
                profile.bufferForPlaybackMs * 2
            )
            .build()

        val extMode = when (decoderMode) {
            "SW" -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            else -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
        }

        val renderersFactory = DefaultRenderersFactory(appContext)
            .setExtensionRendererMode(extMode)

        val player = ExoPlayer.Builder(appContext, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        sharedPlayer = player
        return player
    }

    fun peekPlayer(): ExoPlayer? = sharedPlayer

    fun startServiceIfNeeded(context: Context) {
        if (serviceActive) return
        try {
            val intent = Intent(context.applicationContext, SvideoPlaybackService::class.java)
            ContextCompat.startForegroundService(context.applicationContext, intent)
            serviceActive = true
        } catch (_: Throwable) {
            try {
                context.applicationContext.startService(
                    Intent(context.applicationContext, SvideoPlaybackService::class.java)
                )
                serviceActive = true
            } catch (_: Throwable) {
            }
        }
    }

    fun stopServiceIfRunning(context: Context) {
        if (!serviceActive) return
        try {
            context.applicationContext.stopService(
                Intent(context.applicationContext, SvideoPlaybackService::class.java)
            )
        } catch (_: Throwable) {
        }
        serviceActive = false
    }

    fun markServiceStopped() {
        serviceActive = false
    }

    @Synchronized
    fun stopPlayback(context: Context) {
        try {
            sharedPlayer?.let { p ->
                p.playWhenReady = false
                p.pause()
                p.stop()
            }
        } catch (_: Throwable) {
        }
        stopServiceIfRunning(context)
    }

    @Synchronized
    fun releasePlayer(context: Context) {
        stopServiceIfRunning(context)
        try {
            sharedPlayer?.let { p ->
                p.playWhenReady = false
                p.stop()
                p.release()
            }
        } catch (_: Throwable) {
        }
        sharedPlayer = null
    }
}
