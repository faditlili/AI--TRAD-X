package com.aitradx.provider

data class ProviderSelectionPolicy(
    val allowRemote: Boolean = false,
    val maxLatencyMillis: Long = 15_000,
    val maxFailureRate: Double = 0.25,
    val maxHealthAgeMillis: Long = 60_000
) {
    init {
        require(maxLatencyMillis > 0)
        require(maxFailureRate in 0.0..1.0)
        require(maxHealthAgeMillis > 0)
    }
}
