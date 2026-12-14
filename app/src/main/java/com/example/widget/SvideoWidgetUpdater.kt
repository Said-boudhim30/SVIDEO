package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.db.SvideoDatabase
import com.example.data.db.VideoEntity
import com.example.hardware.DeviceCapabilityEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Locale

object SvideoWidgetContract {
    const val ACTION_WIDGET_OPEN = "com.aistudio.svideo.ACTION_WIDGET_OPEN"
    const val EXTRA_WIDGET_DEST = "extra_widget_dest"
    const val EXTRA_WIDGET_VIDEO_ID = "extra_widget_video_id"

    const val DEST_HOME = "home"
    const val DEST_FOLDERS = "folders"
    const val DEST_VAULT = "vault"
    const val DEST_PLAYLISTS = "playlists"
    const val DEST_HARDWARE = "hardware"
    const val DEST_KIDS = "kids"
    const val DEST_PLAYER = "player"
}

object SvideoWidgetUpdater {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun updateAllWidgets(context: Context) {
        val appContext = context.applicationContext
        scope.launch {
            runCatching {
                val manager = AppWidgetManager.getInstance(appContext)
                updateProvider(appContext, manager, SvideoMiniCinemaWidget::class.java)
                updateProvider(appContext, manager, SvideoContinueWidget::class.java)
                updateProvider(appContext, manager, SvideoQuickHubWidget::class.java)
                updateProvider(appContext, manager, SvideoHardwareWidget::class.java)
                updateProvider(appContext, manager, SvideoStatsWidget::class.java)
            }
        }
    }

    private suspend fun updateProvider(
        context: Context,
        manager: AppWidgetManager,
        cls: Class<out AppWidgetProvider>
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isEmpty()) return
        when (cls) {
            SvideoMiniCinemaWidget::class.java -> updateMiniCinemaWidgets(context, manager, ids)
            SvideoContinueWidget::class.java -> updateContinueWidgets(context, manager, ids)
            SvideoQuickHubWidget::class.java -> updateQuickHubWidgets(context, manager, ids)
            SvideoHardwareWidget::class.java -> updateHardwareWidgets(context, manager, ids)
            SvideoStatsWidget::class.java -> updateStatsWidgets(context, manager, ids)
        }
    }

    suspend fun updateMiniCinemaWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val dao = SvideoDatabase.getInstance(context).svideoDao()
        val topVideos = dao.getTopVideosSync()
        val featured = topVideos.firstOrNull()
        val thumb = loadMiniThumbnailBitmap(context, featured?.uriString)

        val views = RemoteViews(context.packageName, R.layout.widget_mini_cinema)
        if (thumb != null) {
            views.setImageViewBitmap(R.id.cinema_thumb, thumb)
        } else {
            views.setImageViewResource(R.id.cinema_thumb, R.drawable.img_cinema_hero)
        }

        if (featured != null) {
            val resLabel = when {
                featured.height >= 2160 -> "4K"
                featured.height >= 1080 -> "1080p"
                featured.height >= 720 -> "720p"
                else -> "HD"
            }
            views.setTextViewText(R.id.cinema_badge_duration, "$resLabel • ${formatDuration(featured.durationMs)}")
            views.setTextViewText(R.id.cinema_screen_caption, featured.folderName.uppercase(Locale.US))
            views.setTextViewText(R.id.cinema_category_chip, featured.category)
            views.setTextViewText(R.id.cinema_title, featured.title)
            views.setTextViewText(
                R.id.cinema_subtitle,
                "${featured.width}×${featured.height} • ${featured.mimeType.substringAfter('/').uppercase(Locale.US)}"
            )
            val pct = computeProgressPercent(featured)
            views.setProgressBar(R.id.cinema_progress, 100, pct, false)

            val playIntent = createLaunchIntent(
                context,
                requestCode = 1101,
                dest = SvideoWidgetContract.DEST_PLAYER,
                videoId = featured.id
            )
            views.setOnClickPendingIntent(R.id.cinema_mini_screen, playIntent)
            views.setOnClickPendingIntent(R.id.cinema_btn_play, playIntent)
        } else {
            views.setTextViewText(R.id.cinema_title, "SVIDEO Ready")
            views.setTextViewText(R.id.cinema_subtitle, "Tap to pick a video")
            views.setProgressBar(R.id.cinema_progress, 100, 0, false)
            val homeIntent = createLaunchIntent(context, 1102, SvideoWidgetContract.DEST_HOME)
            views.setOnClickPendingIntent(R.id.cinema_mini_screen, homeIntent)
            views.setOnClickPendingIntent(R.id.cinema_btn_play, homeIntent)
        }

        val libraryIntent = createLaunchIntent(context, 1103, SvideoWidgetContract.DEST_HOME)
        views.setOnClickPendingIntent(R.id.cinema_btn_library, libraryIntent)

        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    suspend fun updateContinueWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val dao = SvideoDatabase.getInstance(context).svideoDao()
        val topVideos = dao.getTopVideosSync()
        val totalCount = dao.countPublicVideosSync()
        val first = topVideos.getOrNull(0)
        val second = topVideos.getOrNull(1)

        val thumb1 = loadMiniThumbnailBitmap(context, first?.uriString)
        val thumb2 = if (second != null) loadMiniThumbnailBitmap(context, second.uriString) else null

        val views = RemoteViews(context.packageName, R.layout.widget_continue_watching)
        views.setTextViewText(
            R.id.continue_count_badge,
            if (totalCount == 1) "1 Video" else "$totalCount Videos"
        )
        views.setOnClickPendingIntent(
            R.id.widget_continue_root,
            createLaunchIntent(context, 1200, SvideoWidgetContract.DEST_HOME)
        )

        if (first != null) {
            if (thumb1 != null) views.setImageViewBitmap(R.id.continue_thumb_1, thumb1)
            else views.setImageViewResource(R.id.continue_thumb_1, R.drawable.img_cinema_hero)
            views.setTextViewText(R.id.continue_title_1, first.title)
            views.setTextViewText(R.id.continue_dur_1, formatDuration(first.durationMs))
            views.setProgressBar(R.id.continue_progress_1, 100, computeProgressPercent(first), false)
            views.setOnClickPendingIntent(
                R.id.continue_slot_1,
                createLaunchIntent(context, 1201, SvideoWidgetContract.DEST_PLAYER, first.id)
            )
        } else {
            views.setImageViewResource(R.id.continue_thumb_1, R.drawable.img_cinema_hero)
            views.setTextViewText(R.id.continue_title_1, "Open Video")
            views.setTextViewText(R.id.continue_dur_1, "--:--")
            views.setProgressBar(R.id.continue_progress_1, 100, 0, false)
            views.setOnClickPendingIntent(
                R.id.continue_slot_1,
                createLaunchIntent(context, 1201, SvideoWidgetContract.DEST_HOME)
            )
        }

        if (second != null) {
            if (thumb2 != null) views.setImageViewBitmap(R.id.continue_thumb_2, thumb2)
            else views.setImageViewResource(R.id.continue_thumb_2, R.drawable.img_kids_banner)
            views.setTextViewText(R.id.continue_title_2, second.title)
            views.setTextViewText(R.id.continue_dur_2, formatDuration(second.durationMs))
            views.setProgressBar(R.id.continue_progress_2, 100, computeProgressPercent(second), false)
            views.setOnClickPendingIntent(
                R.id.continue_slot_2,
                createLaunchIntent(context, 1202, SvideoWidgetContract.DEST_PLAYER, second.id)
            )
        } else {
            views.setImageViewResource(R.id.continue_thumb_2, R.drawable.img_kids_banner)
            views.setTextViewText(R.id.continue_title_2, "Pick Device Video")
            views.setTextViewText(R.id.continue_dur_2, "+ Add")
            views.setProgressBar(R.id.continue_progress_2, 100, 0, false)
            views.setOnClickPendingIntent(
                R.id.continue_slot_2,
                createLaunchIntent(context, 1202, SvideoWidgetContract.DEST_FOLDERS)
            )
        }

        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    suspend fun updateQuickHubWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val dao = SvideoDatabase.getInstance(context).svideoDao()
        val featured = dao.getTopVideosSync().firstOrNull()
        val count = dao.countPublicVideosSync()
        val thumb = loadMiniThumbnailBitmap(context, featured?.uriString)

        val views = RemoteViews(context.packageName, R.layout.widget_quick_hub)
        if (thumb != null) views.setImageViewBitmap(R.id.hub_thumb, thumb)
        else views.setImageViewResource(R.id.hub_thumb, R.drawable.img_cinema_hero)

        views.setTextViewText(R.id.hub_featured_title, featured?.title ?: "SVIDEO Library")
        views.setTextViewText(
            R.id.hub_featured_meta,
            "SVIDEO Hub • ${if (count == 1) "1 Video" else "$count Videos"}"
        )

        val watchIntent = if (featured != null) {
            createLaunchIntent(context, 1301, SvideoWidgetContract.DEST_PLAYER, featured.id)
        } else {
            createLaunchIntent(context, 1301, SvideoWidgetContract.DEST_HOME)
        }
        views.setOnClickPendingIntent(R.id.hub_mini_screen, watchIntent)
        views.setOnClickPendingIntent(R.id.hub_play_pill, watchIntent)
        views.setOnClickPendingIntent(
            R.id.hub_btn_folders,
            createLaunchIntent(context, 1302, SvideoWidgetContract.DEST_FOLDERS)
        )
        views.setOnClickPendingIntent(
            R.id.hub_btn_vault,
            createLaunchIntent(context, 1303, SvideoWidgetContract.DEST_VAULT)
        )
        views.setOnClickPendingIntent(
            R.id.hub_btn_playlists,
            createLaunchIntent(context, 1304, SvideoWidgetContract.DEST_PLAYLISTS)
        )
        views.setOnClickPendingIntent(
            R.id.hub_btn_kids,
            createLaunchIntent(context, 1305, SvideoWidgetContract.DEST_KIDS)
        )

        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    fun updateHardwareWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val report = DeviceCapabilityEngine.inspectDevice(context)
        val views = RemoteViews(context.packageName, R.layout.widget_hardware_lab)

        views.setTextViewText(R.id.hw_device_name, report.deviceName)
        views.setTextViewText(
            R.id.hw_tier_badge,
            "${report.tier.name} ${report.adaptiveProfile.recommendedDecoderMode}"
        )

        val totalGb = report.totalRamMb / 1024f
        val availGb = report.availableRamMb / 1024f
        val usedPct = if (report.totalRamMb > 0) {
            (((report.totalRamMb - report.availableRamMb) * 100f) / report.totalRamMb).toInt().coerceIn(5, 100)
        } else 50

        views.setTextViewText(
            R.id.hw_ram_value,
            String.format(Locale.US, "%.1f / %.1f GB free", availGb, totalGb)
        )
        views.setProgressBar(R.id.hw_ram_progress, 100, usedPct, false)

        val clockSuffix = report.maxCpuClockMhz?.let { " • ${it / 1000f}G" } ?: ""
        views.setTextViewText(R.id.hw_cpu_value, "${report.cpuCores} Cores$clockSuffix")
        views.setTextViewText(R.id.hw_display_value, "${report.maxRefreshRateHz.toInt()} Hz")
        val hwCodecs = report.codecs.count { it.isHardwareAccelerated }
        views.setTextViewText(R.id.hw_codecs_value, "$hwCodecs HW")

        views.setOnClickPendingIntent(
            R.id.widget_hardware_root,
            createLaunchIntent(context, 1401, SvideoWidgetContract.DEST_HARDWARE)
        )

        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    suspend fun updateStatsWidgets(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val dao = SvideoDatabase.getInstance(context).svideoDao()
        val topVideos = dao.getTopVideosSync()
        val history = dao.getWatchHistorySync()
        val favCount = dao.countFavoritesSync()
        val libCount = dao.countPublicVideosSync()

        val featured = topVideos.firstOrNull()
        val totalWatchMin = (history.sumOf { it.watchedDurationMs } / 60_000L).toInt()
        val thumb = loadMiniThumbnailBitmap(context, featured?.uriString)

        val views = RemoteViews(context.packageName, R.layout.widget_watch_stats)
        if (thumb != null) views.setImageViewBitmap(R.id.stats_thumb, thumb)
        else views.setImageViewResource(R.id.stats_thumb, R.drawable.img_cinema_hero)

        views.setTextViewText(
            R.id.stats_last_title,
            history.firstOrNull()?.videoTitle ?: featured?.title ?: "SVIDEO Ready"
        )
        views.setTextViewText(R.id.stats_watch_mins, "${totalWatchMin}m")
        views.setTextViewText(R.id.stats_videos_count, libCount.toString())
        views.setTextViewText(R.id.stats_fav_count, favCount.toString())

        views.setOnClickPendingIntent(
            R.id.widget_stats_root,
            createLaunchIntent(context, 1501, SvideoWidgetContract.DEST_PLAYLISTS)
        )
        val resumeIntent = if (featured != null) {
            createLaunchIntent(context, 1502, SvideoWidgetContract.DEST_PLAYER, featured.id)
        } else {
            createLaunchIntent(context, 1502, SvideoWidgetContract.DEST_HOME)
        }
        views.setOnClickPendingIntent(R.id.stats_resume_pill, resumeIntent)

        appWidgetIds.forEach { manager.updateAppWidget(it, views) }
    }

    private fun createLaunchIntent(
        context: Context,
        requestCode: Int,
        dest: String,
        videoId: Long = -1L
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = SvideoWidgetContract.ACTION_WIDGET_OPEN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(SvideoWidgetContract.EXTRA_WIDGET_DEST, dest)
            putExtra(SvideoWidgetContract.EXTRA_WIDGET_VIDEO_ID, videoId)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun computeProgressPercent(video: VideoEntity): Int {
        if (video.durationMs <= 0L || video.lastPositionMs <= 0L) return 0
        return ((video.lastPositionMs * 100L) / video.durationMs).toInt().coerceIn(0, 100)
    }

    private fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hrs = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hrs > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    private fun loadMiniThumbnailBitmap(context: Context, uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        if (uriString.startsWith("android.resource://")) {
            return decodeSampledHero(context)
        }
        if (uriString.startsWith("http://") || uriString.startsWith("https://")) {
            return decodeSampledHero(context)
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uriString))
            val frame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.frameAtTime
            if (frame != null) {
                scaleBitmapMax(frame, 320, 180)
            } else {
                decodeSampledHero(context)
            }
        } catch (_: Throwable) {
            decodeSampledHero(context)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeSampledHero(context: Context): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.img_cinema_hero, opts)
            raw?.let { scaleBitmapMax(it, 320, 180) }
        } catch (_: Throwable) {
            null
        }
    }

    private fun scaleBitmapMax(src: Bitmap, maxW: Int, maxH: Int): Bitmap {
        if (src.width <= maxW && src.height <= maxH) return src
        val ratio = minOf(maxW.toFloat() / src.width, maxH.toFloat() / src.height)
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }
}
