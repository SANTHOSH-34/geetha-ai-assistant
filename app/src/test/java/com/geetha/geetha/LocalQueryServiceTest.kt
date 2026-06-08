package com.geetha.geetha

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.geetha.geetha.services.LocalQueryService
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalQueryServiceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val service = LocalQueryService()

    @Test
    fun returnsBatteryPercentage() {
        val battery = service.getBattery(context)
        assertTrue(battery in 0..100)
    }
    
    @Test
    fun returnsTime() {
        val time = service.getTime()
        assertTrue(time.matches(Regex("\\d{2}:\\d{2}"))) // Format: HH:mm
    }
    
    @Test
    fun returnsWifiStatus() {
        val status = service.getWifiStatus(context)
        assertTrue(status in listOf("Wi‑Fi", "Cellular", "Offline"))
    }
}

