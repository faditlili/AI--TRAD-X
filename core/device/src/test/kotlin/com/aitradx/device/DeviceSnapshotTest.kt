package com.aitradx.device

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class DeviceSnapshotTest {
    @Test
    fun acceptsCompleteDeviceSnapshot() {
        val snapshot = DeviceSnapshot(
            capturedAt = 1_000L,
            availableMemoryBytes = 400L,
            totalMemoryBytes = 1_000L,
            thermalStatus = 1,
            batteryPercent = 85,
            isCharging = true,
            networkTransport = setOf(NetworkTransport.WIFI),
            validatedInternet = true
        )

        assertEquals(85, snapshot.batteryPercent)
        assertEquals(setOf(NetworkTransport.WIFI), snapshot.networkTransport)
    }

    @Test
    fun acceptsUnavailableOptionalTelemetry() {
        val snapshot = DeviceSnapshot(
            capturedAt = 1_000L,
            availableMemoryBytes = null,
            totalMemoryBytes = null,
            thermalStatus = null,
            batteryPercent = null,
            isCharging = null,
            networkTransport = emptySet(),
            validatedInternet = false
        )

        assertEquals(null, snapshot.batteryPercent)
    }

    @Test
    fun rejectsNegativeCaptureTimestamp() {
        assertFailsWith<IllegalArgumentException> { snapshot(capturedAt = -1L) }
    }

    @Test
    fun rejectsInvalidMemoryRanges() {
        assertFailsWith<IllegalArgumentException> { snapshot(available = -1L) }
        assertFailsWith<IllegalArgumentException> { snapshot(total = 0L) }
        assertFailsWith<IllegalArgumentException> {
            snapshot(available = 1_001L, total = 1_000L)
        }
    }

    @Test
    fun rejectsInvalidBatteryPercentage() {
        assertFailsWith<IllegalArgumentException> { snapshot(battery = -1) }
        assertFailsWith<IllegalArgumentException> { snapshot(battery = 101) }
    }

    @Test
    fun rejectsNegativeThermalStatus() {
        assertFailsWith<IllegalArgumentException> { snapshot(thermal = -1) }
    }

    private fun snapshot(
        capturedAt: Long = 1_000L,
        available: Long? = 500L,
        total: Long? = 1_000L,
        thermal: Int? = 0,
        battery: Int? = 50
    ) = DeviceSnapshot(
        capturedAt = capturedAt,
        availableMemoryBytes = available,
        totalMemoryBytes = total,
        thermalStatus = thermal,
        batteryPercent = battery,
        isCharging = false,
        networkTransport = emptySet(),
        validatedInternet = false
    )
}
