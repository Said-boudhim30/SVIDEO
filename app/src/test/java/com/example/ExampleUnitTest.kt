package com.example

import com.example.data.db.VideoEntity
import com.example.data.media.M3uAndFrameHelper
import com.example.data.media.SubtitleHelper
import com.example.data.prefs.AppLanguage
import com.example.ui.components.VideoSortFilterEngine
import com.example.ui.components.VideoSortOption
import com.example.ui.components.VideoTypeFilter
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDurationMs
import com.example.ui.i18n.stringsFor
import com.example.widget.SvideoWidgetContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class ExampleUnitTest {
    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", formatDurationMs(0L))
        assertEquals("01:05", formatDurationMs(65_000L))
        assertEquals("1:01:01", formatDurationMs(3_661_000L))
    }

    @Test
    fun formatBytes_formatsUnitsCorrectly() {
        assertEquals("", formatBytes(0L))
        assertEquals("512 KB", formatBytes(512L * 1024L))
        assertEquals("2.0 GB", formatBytes(2L * 1024L * 1024L * 1024L))
    }

    @Test
    fun strings_allLanguagesHaveNonBlankAppNameAndNavLabels() {
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            assertEquals("SVIDEO", s.appName)
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.navFolders.isNotBlank())
            assertTrue(s.navPlaylists.isNotBlank())
            assertTrue(s.navSettings.isNotBlank())
            assertTrue(s.sleepTimer.isNotBlank())
            assertTrue(s.abLoop.isNotBlank())
            assertTrue(s.sortByLabel.isNotBlank())
            assertTrue(s.rotateScreen.isNotBlank())
        }
    }

    @Test
    fun buildConfig_andWidgetContract_matchVersion13() {
        assertEquals("1.3", BuildConfig.VERSION_NAME)
        assertEquals(4, BuildConfig.VERSION_CODE)
        assertEquals("com.aistudio.svideo.sb74xk", BuildConfig.APPLICATION_ID)
        assertEquals("com.aistudio.svideo.ACTION_WIDGET_OPEN", SvideoWidgetContract.ACTION_WIDGET_OPEN)
    }

    @Test
    fun m3uParser_extractsExtinfTitlesAndStreams() {
        val sample = """
            #EXTM3U
            #EXTINF:-1,Atlas Cinema Live
            https://example.com/live/atlas.m3u8
            #EXTINF:120,Documentary HD
            rtsp://streams.example.com/doc
        """.trimIndent()
        val parsed = M3uAndFrameHelper.parseM3uContent(sample)
        assertEquals(2, parsed.size)
        assertEquals("Atlas Cinema Live", parsed[0].title)
        assertEquals("https://example.com/live/atlas.m3u8", parsed[0].url)
        assertEquals("Documentary HD", parsed[1].title)
        assertEquals("rtsp://streams.example.com/doc", parsed[1].url)
    }

    @Test
    fun subtitleHelper_decodesWindows1256AndShiftsTimestamps() {
        val arabic = "مرحبا بكم في SVIDEO"
        val win1256Bytes = arabic.toByteArray(Charset.forName("windows-1256"))
        assertEquals(arabic, SubtitleHelper.decodeSmartCharset(win1256Bytes))

        val srt = "1\n00:00:01,500 --> 00:00:04,000\nمرحبا\n"
        val shifted = SubtitleHelper.shiftCueTimestamps(srt, 2500L)
        assertTrue(shifted.contains("00:00:04,000 --> 00:00:06,500"))
    }

    @Test
    fun videoSortFilterEngine_isolatesFoldersFiltersTypesAndSortsCorrectly() {
        val v1 = VideoEntity(
            id = 1,
            title = "Zebra Clip",
            uriString = "content://media/video/1.mkv",
            folderName = "Movies",
            category = "Movies",
            mimeType = "video/x-matroska",
            durationMs = 120_000L,
            sizeBytes = 500_000L,
            width = 1920,
            height = 1080,
            addedAt = 100L
        )
        val v2 = VideoEntity(
            id = 2,
            title = "Atlas Short",
            uriString = "content://media/video/2.mp4",
            folderName = "Camera",
            category = "Clips",
            mimeType = "video/mp4",
            durationMs = 30_000L,
            sizeBytes = 900_000L,
            width = 1080,
            height = 1920,
            addedAt = 300L
        )
        val v3 = VideoEntity(
            id = 3,
            title = "Live Atlas",
            uriString = "https://cdn.example.com/live.m3u8",
            folderName = "Streams",
            category = "Live",
            mimeType = "application/x-mpegurl",
            durationMs = 0L,
            sizeBytes = 0L,
            isStream = true,
            width = 1280,
            height = 720,
            addedAt = 200L
        )
        val all = listOf(v1, v2, v3)

        assertEquals("MKV", VideoSortFilterEngine.videoFormatTag(v1))
        assertEquals("MP4", VideoSortFilterEngine.videoFormatTag(v2))
        assertEquals("HLS", VideoSortFilterEngine.videoFormatTag(v3))

        val nameAsc = VideoSortFilterEngine.filterAndSort(all, sortOption = VideoSortOption.NAME_ASC)
        assertEquals(listOf(2L, 3L, 1L), nameAsc.map { it.id })

        val bySize = VideoSortFilterEngine.filterAndSort(all, sortOption = VideoSortOption.SIZE_DESC)
        assertEquals(listOf(2L, 1L, 3L), bySize.map { it.id })

        val portraitOnly = VideoSortFilterEngine.filterAndSort(all, typeFilter = VideoTypeFilter.PORTRAIT)
        assertEquals(listOf(2L), portraitOnly.map { it.id })

        val landscapeOnly = VideoSortFilterEngine.filterAndSort(all, typeFilter = VideoTypeFilter.LANDSCAPE)
        assertEquals(listOf(3L, 1L), landscapeOnly.map { it.id })

        val moviesOnly = VideoSortFilterEngine.filterAndSort(all, folderIsolation = "Movies")
        assertEquals(listOf(1L), moviesOnly.map { it.id })

        val grouped = VideoSortFilterEngine.groupByFolder(all)
        assertEquals(listOf("Camera", "Movies", "Streams"), grouped.map { it.first })
    }
}
