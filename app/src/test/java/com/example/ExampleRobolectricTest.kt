package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.hardware.DeviceCapabilityEngine
import com.example.security.VaultCryptoEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches SVIDEO`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SVIDEO", appName)
    }

    @Test
    fun `device hardware inspection returns valid metrics`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = DeviceCapabilityEngine.inspectDevice(context)
        assertTrue(report.cpuCores >= 1)
        assertTrue(report.totalRamMb > 0L)
    }

    @Test
    fun `vault pin hashing generates salted pbkdf2 format`() {
        val hash1 = VaultCryptoEngine.hashPin("2468")
        val hash2 = VaultCryptoEngine.hashPin("2468")
        assertTrue(hash1.contains(":"))
        assertTrue(hash1 != hash2)
    }
}
