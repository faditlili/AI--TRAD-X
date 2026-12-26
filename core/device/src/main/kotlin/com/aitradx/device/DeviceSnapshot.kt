package com.aitradx.device

data class DeviceSnapshot(
    val capturedAt: Long,
    val availableMemoryBytes: Long?,
    val totalMemoryBytes: Long?,
    val thermalStatus: Int?,
    val batteryPercent: Int?,
    val isCharging: Boolean?,
    val networkTransport: Set<NetworkTransport>,
    val validatedInternet: Boolean
) {
    init {
        require(capturedAt >= 0) { "capture timestamp must be non-negative" }
        require(availableMemoryBytes == null || availableMemoryBytes >= 0) {
            "available memory must be non-negative"
        }
        require(totalMemoryBytes == null || totalMemoryBytes > 0) {
            "total memory must be positive"
        }
        require(
            availableMemoryBytes == null ||
                totalMemoryBytes == null ||
                availableMemoryBytes <= totalMemoryBytes
        ) { "available memory cannot exceed total memory" }
        require(thermalStatus == null || thermalStatus >= 0) {
            "thermal status must be non-negative"
        }
        require(batteryPercent == null || batteryPercent in 0..100) {
            "battery percentage must be between 0 and 100"
        }
    }
}

enum class NetworkTransport { WIFI, CELLULAR, ETHERNET, VPN, OTHER }
