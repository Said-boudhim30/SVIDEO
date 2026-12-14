package com.example.data.media

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale
import java.util.regex.Pattern

/**
 * Real subtitle processor:
 * 1. Detects UTF-8 vs Windows-1256 (Arabic ANSI) / UTF-16 so Arabic SRT captions never appear garbled.
 * 2. Applies millisecond delay shifting directly to SRT / VTT timestamps and caches clean UTF-8 output.
 */
object SubtitleHelper {

    private val TIME_PATTERN: Pattern = Pattern.compile(
        "(\\d{1,2}:\\d{2}:\\d{2}[,.]\\d{3})\\s*-->\\s*(\\d{1,2}:\\d{2}:\\d{2}[,.]\\d{3})"
    )

    suspend fun prepareSubtitleUri(
        context: Context,
        sourceUri: Uri,
        delayMs: Long,
        videoId: Long
    ): Uri? = withContext(Dispatchers.IO) {
        val rawBytes = readBytes(context, sourceUri) ?: return@withContext null
        if (rawBytes.isEmpty()) return@withContext null

        val decodedText = decodeSmartCharset(rawBytes)
        val isVtt = sourceUri.toString().endsWith(".vtt", ignoreCase = true) ||
            decodedText.trimStart().startsWith("WEBVTT", ignoreCase = true)

        val shifted = if (delayMs == 0L) {
            decodedText
        } else {
            shiftCueTimestamps(decodedText, delayMs)
        }

        val dir = File(context.cacheDir, "subtitles").apply { mkdirs() }
        val ext = if (isVtt) "vtt" else "srt"
        val outFile = File(dir, "sub_${videoId}_${delayMs}.$ext")
        outFile.writeText(shifted, Charsets.UTF_8)
        Uri.fromFile(outFile)
    }

    private fun readBytes(context: Context, uri: Uri): ByteArray? {
        return try {
            if (uri.scheme == "file" && uri.path != null) {
                File(uri.path!!).readBytes()
            } else {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }
        } catch (_: Throwable) {
            null
        }
    }

    internal fun decodeSmartCharset(bytes: ByteArray): String {
        // Check BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }

        // Strict UTF-8 validation
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            // Fallback to Arabic Windows-1256 (most common encoding for legacy Arabic .srt files)
            try {
                String(bytes, Charset.forName("windows-1256"))
            } catch (_: Throwable) {
                String(bytes, Charsets.ISO_8859_1)
            }
        }
    }

    internal fun shiftCueTimestamps(content: String, delayMs: Long): String {
        val sb = StringBuilder(content.length)
        content.lineSequence().forEach { line ->
            val matcher = TIME_PATTERN.matcher(line)
            if (matcher.find()) {
                val startStr = matcher.group(1) ?: ""
                val endStr = matcher.group(2) ?: ""
                val useDot = startStr.contains('.')
                val newStart = formatTimestamp((parseTimestampMs(startStr) + delayMs).coerceAtLeast(0L), useDot)
                val newEnd = formatTimestamp((parseTimestampMs(endStr) + delayMs).coerceAtLeast(0L), useDot)
                val replaced = "$newStart --> $newEnd" + line.substring(matcher.end())
                sb.append(replaced).append('\n')
            } else {
                sb.append(line).append('\n')
            }
        }
        return sb.toString()
    }

    private fun parseTimestampMs(ts: String): Long {
        val clean = ts.trim().replace(',', '.')
        val parts = clean.split(':')
        if (parts.size != 3) return 0L
        val h = parts[0].toLongOrNull() ?: 0L
        val m = parts[1].toLongOrNull() ?: 0L
        val secParts = parts[2].split('.')
        val s = secParts.getOrNull(0)?.toLongOrNull() ?: 0L
        val ms = secParts.getOrNull(1)?.padEnd(3, '0')?.take(3)?.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + ms
    }

    private fun formatTimestamp(totalMs: Long, useDot: Boolean): String {
        val clamped = totalMs.coerceAtLeast(0L)
        val h = clamped / 3_600_000L
        val m = (clamped % 3_600_000L) / 60_000L
        val s = (clamped % 60_000L) / 1000L
        val ms = clamped % 1000L
        val sep = if (useDot) '.' else ','
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", h, m, s, sep, ms)
    }
}
