package com.aitradx.device

/**
 * Normalized charging telemetry. UNKNOWN is distinct from NOT_CHARGING:
 * an unavailable OS battery broadcast must never be rendered as a confirmed
 * discharging state.
 */
enum class BatteryChargeState {
    CHARGING,
    FULL,
    NOT_CHARGING,
    DISCHARGING,
    UNKNOWN
}

fun BatteryChargeState.toIsCharging(): Boolean? = when (this) {
    BatteryChargeState.CHARGING, BatteryChargeState.FULL -> true
    BatteryChargeState.NOT_CHARGING, BatteryChargeState.DISCHARGING -> false
    BatteryChargeState.UNKNOWN -> null
}
