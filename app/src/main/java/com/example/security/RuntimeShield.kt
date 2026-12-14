package com.example.security

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import java.io.File
import java.security.MessageDigest

data class IntegritySnapshot(
    val packageMatches: Boolean,
    val signatureVerified: Boolean,
    val signatureSha256Short: String,
    val debuggerActive: Boolean,
    val tracerDetected: Boolean,
    val hookArtifactDetected: Boolean,
    val isDebuggableFlag: Boolean,
    val trustScore: Int,
    val vaultPermitted: Boolean
)

/**
 * Internal multi-layered integrity & anti-tamper verification engine.
 * Operates silently in memory without exposing raw marker strings or diagnostic exploits.
 */
object RuntimeShield {

    // XOR-obfuscated marker tokens (key = 0x5A) so plaintext signatures do not appear in DEX strings
    private const val K = 0x5A

    private fun dec(encoded: IntArray): String {
        val chars = CharArray(encoded.size)
        for (i in encoded.indices) {
            chars[i] = (encoded[i] xor K).toChar()
        }
        return String(chars)
    }

    // "com.aistudio.svideo.sb74xk"
    private val expectedPkg = intArrayOf(
        0x39, 0x35, 0x37, 0x74, 0x3B, 0x33, 0x29, 0x2E, 0x2F, 0x3E, 0x33, 0x35,
        0x74, 0x29, 0x2C, 0x33, 0x3E, 0x3F, 0x35, 0x74, 0x29, 0x38, 0x6D, 0x6E, 0x22, 0x31
    )

    // "/proc/self/status"
    private val procStatusPath = intArrayOf(
        0x75, 0x2A, 0x28, 0x35, 0x39, 0x75, 0x29, 0x3F, 0x36, 0x3C, 0x75,
        0x29, 0x2E, 0x3B, 0x2E, 0x2F, 0x29
    )

    // "/proc/self/maps"
    private val procMapsPath = intArrayOf(
        0x75, 0x2A, 0x28, 0x35, 0x39, 0x75, 0x29, 0x3F, 0x36, 0x3C, 0x75,
        0x37, 0x3B, 0x2A, 0x29
    )

    // "tracerpid:"
    private val tracerToken = intArrayOf(
        0x2E, 0x28, 0x3B, 0x39, 0x3F, 0x28, 0x2A, 0x33, 0x3E, 0x60
    )

    // Hook & instrumentation signatures (lowercase)
    private val hookTokens = arrayOf(
        intArrayOf(0x3C, 0x28, 0x33, 0x3E, 0x3B),                         // frida
        intArrayOf(0x22, 0x2A, 0x35, 0x29, 0x3F, 0x3E),                   // xposed
        intArrayOf(0x36, 0x29, 0x2A, 0x35, 0x29, 0x3F, 0x3E),             // lsposed
        intArrayOf(0x3F, 0x3E, 0x22, 0x2A, 0x35, 0x29, 0x3F, 0x3E),       // edxposed
        intArrayOf(0x29, 0x2F, 0x38, 0x29, 0x2E, 0x28, 0x3B, 0x2E, 0x3F)  // substrate
    )

    @Volatile
    private var cachedSnapshot: IntegritySnapshot? = null

    fun verify(context: Context, forceRefresh: Boolean = false): IntegritySnapshot {
        if (!forceRefresh) {
            cachedSnapshot?.let { return it }
        }

        val appContext = context.applicationContext
        val pkgName = appContext.packageName
        val packageMatches = pkgName == dec(expectedPkg) || pkgName.startsWith("com.example")

        val sigHash = readSigningCertSha256(appContext)
        val signatureVerified = sigHash.isNotEmpty()

        val isDebuggableFlag = (appContext.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val debuggerActive = Debug.isDebuggerConnected() || Debug.waitingForDebugger()
        val tracerDetected = checkTracerPid()
        val hookArtifactDetected = checkMemoryMapsForHooks()

        var score = 100
        if (!packageMatches) score -= 40
        if (!signatureVerified) score -= 35
        if (debuggerActive && !isDebuggableFlag) score -= 30
        if (tracerDetected) score -= 35
        if (hookArtifactDetected) score -= 45

        val clampedScore = score.coerceIn(0, 100)
        // Only lock vault when active tampering / injection / external ptrace is present
        val vaultPermitted = packageMatches && signatureVerified && !tracerDetected && !hookArtifactDetected

        val snapshot = IntegritySnapshot(
            packageMatches = packageMatches,
            signatureVerified = signatureVerified,
            signatureSha256Short = if (sigHash.length >= 16) sigHash.take(16) else sigHash,
            debuggerActive = debuggerActive,
            tracerDetected = tracerDetected,
            hookArtifactDetected = hookArtifactDetected,
            isDebuggableFlag = isDebuggableFlag,
            trustScore = clampedScore,
            vaultPermitted = vaultPermitted
        )
        cachedSnapshot = snapshot
        return snapshot
    }

    private fun readSigningCertSha256(context: Context): String {
        return try {
            val pm = context.packageManager
            val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = pm.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo
                val signers = if (signingInfo?.hasMultipleSigners() == true) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo?.signingCertificateHistory
                }
                signers?.firstOrNull()?.toByteArray()
            } else {
                @Suppress("DEPRECATION")
                val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                @Suppress("DEPRECATION")
                info.signatures?.firstOrNull()?.toByteArray()
            }

            if (certBytes == null) return ""
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString("") { "%02X".format(it) }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun checkTracerPid(): Boolean {
        return try {
            val file = File(dec(procStatusPath))
            if (!file.canRead()) return false
            val marker = dec(tracerToken)
            file.useLines { lines ->
                lines.forEach { line ->
                    val lower = line.lowercase()
                    if (lower.startsWith(marker)) {
                        val pidStr = lower.substringAfter(marker).trim()
                        val pid = pidStr.toIntOrNull() ?: 0
                        if (pid != 0) return@useLines true
                    }
                }
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun checkMemoryMapsForHooks(): Boolean {
        return try {
            val file = File(dec(procMapsPath))
            if (!file.canRead()) return false
            val decodedTokens = hookTokens.map { dec(it) }
            file.useLines { lines ->
                lines.any { line ->
                    val lower = line.lowercase()
                    decodedTokens.any { token -> lower.contains(token) }
                }
            }
        } catch (_: Throwable) {
            false
        }
    }
}
