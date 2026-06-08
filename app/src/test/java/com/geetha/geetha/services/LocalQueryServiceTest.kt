package com.geetha.geetha.services

import android.content.Context
import android.net.ConnectivityManager
import android.os.BatteryManager
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mock
import org.mockito.Mockito.*
import org.mockito.MockitoAnnotations

class LocalQueryServiceTest {

    @Mock
    private lateinit var context: Context

    @Mock
    private lateinit var batteryManager: BatteryManager

    @Mock
    private lateinit var connectivityManager: ConnectivityManager

    private lateinit var localQueryService: LocalQueryService

    @Before
    fun setup() {
        MockitoAnnotations.openMocks(this)
        localQueryService = LocalQueryService()
        
        `when`(context.getSystemService(Context.BATTERY_SERVICE)).thenReturn(batteryManager)
        `when`(context.getSystemService(Context.CONNECTIVITY_SERVICE)).thenReturn(connectivityManager)
    }

    @Test
    fun `test getTime returns valid format`() {
        // When
        val time = localQueryService.getTime()

        // Then
        assertTrue(time.matches(Regex("\\d{2}:\\d{2}")))
    }

    @Test
    fun `test getBattery returns valid percentage`() {
        // Given
        `when`(batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)).thenReturn(75)

        // When
        val battery = localQueryService.getBattery(context)

        // Then
        assertTrue(battery in 0..100)
        assertEquals(75, battery)
    }

    @Test
    fun `test getWifiStatus returns valid status`() {
        // When
        val status = localQueryService.getWifiStatus(context)

        // Then
        assertTrue(status in listOf("Wi‑Fi", "Cellular", "Offline"))
    }

    @Test
    fun `test getDeviceStatus returns device info`() {
        // When
        val status = localQueryService.getDeviceStatus(context)

        // Then
        assertTrue(status.contains("Device:") || status.contains("Battery:"))
    }
}

