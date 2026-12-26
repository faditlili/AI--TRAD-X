package com.aitradx.device

import kotlin.test.Test
import kotlin.test.assertEquals

class BatteryChargeStateTest {
    @Test
    fun chargingAndFullAreReportedAsCharging() {
        assertEquals(true, BatteryChargeState.CHARGING.toIsCharging())
        assertEquals(true, BatteryChargeState.FULL.toIsCharging())
    }

    @Test
    fun dischargingAndNotChargingAreReportedAsNotCharging() {
        assertEquals(false, BatteryChargeState.DISCHARGING.toIsCharging())
        assertEquals(false, BatteryChargeState.NOT_CHARGING.toIsCharging())
    }

    @Test
    fun unknownBatteryStatusRemainsUnknown() {
        assertEquals(null, BatteryChargeState.UNKNOWN.toIsCharging())
    }
}
