package com.aitradx.provider

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ProviderRouterTest {
    private val policy = ProviderSelectionPolicy(allowRemote = true, maxHealthAgeMillis = 5_000)
    private val provider = ProviderConfig("p1", "https://example.com", "model", true, 5_000)

    @Test
    fun remoteDisabledByDefault() {
        assertNull(ProviderRouter(ProviderSelectionPolicy()).select(listOf(provider), listOf(healthy()), now))
    }

    @Test
    fun selectsFreshHealthyProvider() {
        assertEquals(provider, ProviderRouter(policy).select(listOf(provider), listOf(healthy()), now))
    }

    @Test
    fun rejectsStaleHealthReport() {
        assertNull(ProviderRouter(policy).select(listOf(provider), listOf(healthy(observedAt = now - 5_001)), now))
    }

    @Test
    fun rejectsFutureDatedHealthReport() {
        assertNull(ProviderRouter(policy).select(listOf(provider), listOf(healthy(observedAt = now + 1)), now))
    }

    @Test
    fun rejectsMissingLatencyAndUnhealthyReports() {
        assertNull(ProviderRouter(policy).select(listOf(provider), listOf(healthy(latency = null)), now))
        assertNull(ProviderRouter(policy).select(listOf(provider), listOf(healthy(availability = ProviderAvailability.DEGRADED)), now))
        assertNull(ProviderRouter(policy).select(listOf(provider), listOf(healthy(failureRate = 0.26)), now))
    }

    @Test
    fun rejectsAmbiguousDuplicateHealthAndProviderIds() {
        assertNull(ProviderRouter(policy).select(listOf(provider), listOf(healthy(), healthy()), now))
        assertNull(ProviderRouter(policy).select(listOf(provider, provider), listOf(healthy()), now))
    }

    @Test
    fun choosesLowestLatencyAndBreaksTiesDeterministically() {
        val p2 = provider.copy(id = "p2")
        val p3 = provider.copy(id = "p3")
        val reports = listOf(
            healthy(providerId = "p1", latency = 100),
            healthy(providerId = "p2", latency = 50),
            healthy(providerId = "p3", latency = 50)
        )
        assertEquals("p2", ProviderRouter(policy).select(listOf(p3, provider, p2), reports, now)?.id)
    }

    private fun healthy(
        providerId: String = "p1",
        observedAt: Long = now,
        latency: Long? = 1_000,
        availability: ProviderAvailability = ProviderAvailability.HEALTHY,
        failureRate: Double = 0.01
    ) = ProviderHealth(providerId, availability, observedAt, latency, failureRate)

    private companion object {
        const val now = 100_000L
    }
}
