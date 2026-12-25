package com.aitradx.device
data class DeviceSnapshot(
 val capturedAt:Long,
 val availableMemoryBytes:Long?,
 val totalMemoryBytes:Long?,
 val thermalStatus:Int?,
 val batteryPercent:Int?,
 val isCharging:Boolean?,
 val networkTransport:Set<NetworkTransport>,
 val validatedInternet:Boolean
)
enum class NetworkTransport { WIFI, CELLULAR, ETHERNET, VPN, OTHER }
