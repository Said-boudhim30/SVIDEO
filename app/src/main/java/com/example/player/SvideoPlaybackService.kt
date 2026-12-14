package com.example.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.hardware.DeviceCapabilityEngine

/**
 * Media3 MediaSessionService supporting background playback, lockscreen controls,
 * and automatic hardware-tuned buffer sizing.
 */
@OptIn(UnstableApi::class)
class SvideoPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val existing = SvideoPlaybackBridge.peekPlayer()
        val player = existing ?: run {
            val hwReport = DeviceCapabilityEngine.fastInitialReport(this)
            SvideoPlaybackBridge.getOrCreatePlayer(this, hwReport.adaptiveProfile, "HW")
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionPendingIntent = PendingIntent.getActivity(
            this,
            901,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionPendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        try {
            mediaSession?.player?.let { p ->
                p.playWhenReady = false
                p.pause()
                p.stop()
            }
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Throwable) {
        }
        try {
            mediaSession?.release()
            mediaSession = null
        } catch (_: Throwable) {
        }
        SvideoPlaybackBridge.releasePlayer(this)
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        mediaSession?.release()
        mediaSession = null
        SvideoPlaybackBridge.markServiceStopped()
        super.onDestroy()
    }
}
