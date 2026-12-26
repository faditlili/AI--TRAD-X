package com.aitradx.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class ProviderExecutionCoordinatorTest {
    private val request = ProviderRequest("analysis", 64, "req-1")
    private val config = ProviderConfig("p1", "https://example.com/v1", "model", true, 100)
    private val health = ProviderHealth("p1", ProviderAvailability.HEALTHY, 100, 10, 0.0)

    @Test
    fun executesSelectedProviderOnceByDefault() = runBlocking {
        var calls = 0
        val adapter = adapter("p1") { calls++; response() }
        val result = coordinator().execute(request, listOf(config), listOf(adapter), listOf(health), emptyMap(), nowMillis = { 100 })
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals(1, calls)
        assertEquals(1, (result as ProviderExecutionResult.Success).attempts)
    }

    @Test
    fun reservesQuotaBeforeDispatchAndSettlesActualUsage() = runBlocking {
        val ledger = QuotaLedger(QuotaBudget(2, 100, 10_000), "day")
        var calls = 0
        val adapter = adapter("p1") { calls++; ProviderResponse("ok", 10, 5, 1) }
        val policy = ProviderQuotaPolicy(ledger, TokenPricing(100, 200), 20)
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter), listOf(health), emptyMap(),
            nowMillis = { 100 }, quotaPolicies = mapOf("p1" to policy)
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals(1, calls)
        assertEquals(1, ledger.snapshot().committedRequests)
        assertEquals(15, ledger.snapshot().committedTokens)
        assertEquals(2, ledger.snapshot().committedSpendMicros)
        assertEquals(0, ledger.snapshot().pendingRequests)
    }

    @Test
    fun rejectsQuotaBeforeCallingProvider() = runBlocking {
        val ledger = QuotaLedger(QuotaBudget(0, 0, 0), "day")
        var calls = 0
        val adapter = adapter("p1") { calls++; response() }
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter), listOf(health), emptyMap(),
            nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to ProviderQuotaPolicy(ledger, TokenPricing(1, 1), 20))
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderQuotaExceededException>((result as ProviderExecutionResult.Failure).cause)
        assertEquals(0, calls)
    }

    @Test
    fun retainsReservationWhenProviderUsageIsUnknown() = runBlocking {
        val ledger = QuotaLedger(QuotaBudget(2, 100, 10_000), "day")
        val adapter = adapter("p1") { ProviderResponse("ok", null, null, 1) }
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter), listOf(health), emptyMap(),
            nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to ProviderQuotaPolicy(ledger, TokenPricing(1, 1), 20))
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals(1, ledger.snapshot().pendingRequests)
        assertEquals(84, ledger.snapshot().reservedTokens)
    }

    @Test
    fun retriesOnlyWhenCallerDeclaresRepeatSafeAndFailureIsRetryable() = runBlocking {
        var calls = 0
        val adapter = adapter("p1") {
            calls++
            if (calls == 1) throw IllegalStateException("temporary")
            response()
        }
        val result = coordinator(retryable = { it is IllegalStateException }).execute(
            request, listOf(config), listOf(adapter), listOf(health), emptyMap(), repeatSafe = true, nowMillis = { 100 }
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals(2, calls)
        assertEquals(2, (result as ProviderExecutionResult.Success).attempts)
    }

    @Test
    fun doesNotRetryPermanentFailure() = runBlocking {
        var calls = 0
        val adapter = adapter("p1") { calls++; throw IllegalArgumentException("invalid request") }
        val result = coordinator(retryable = { it is IllegalStateException }).execute(
            request, listOf(config), listOf(adapter), listOf(health), emptyMap(), repeatSafe = true, nowMillis = { 100 }
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertEquals(1, calls)
    }

    @Test
    fun propagatesCallerCancellationAndReleasesHalfOpenProbe() = runBlocking {
        val breaker = CircuitBreaker(1, 10)
        breaker.recordFailure(0)
        breaker.allowRequest(10)
        val adapter = adapter("p1") { throw CancellationException("caller cancelled") }
        assertFailsWith<CancellationException> {
            coordinator().execute(
                request, listOf(config), listOf(adapter), listOf(health),
                mapOf("p1" to breaker), nowMillis = { 100 }
            )
        }
        assertEquals(BreakerState.HALF_OPEN, breaker.state(100))
        kotlin.test.assertTrue(breaker.allowRequest(100))
    }

    @Test
    fun timeoutIsReportedAsProviderFailure() = runBlocking {
        val slowConfig = config.copy(timeoutMillis = 5)
        val adapter = adapter("p1") { delay(100); response() }
        val result = coordinator().execute(
            request, listOf(slowConfig), listOf(adapter), listOf(health), emptyMap(), nowMillis = { 100 }
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderTimeoutException>((result as ProviderExecutionResult.Failure).cause)
    }

    @Test
    fun fallsBackOnlyWhenExplicitlyEnabledAndRepeatSafe() = runBlocking {
        var fallbackCalls = 0
        val secondConfig = config.copy(id = "p2")
        val secondHealth = ProviderHealth("p2", ProviderAvailability.HEALTHY, 100, 20, 0.0)
        val first = adapter("p1") { throw IllegalArgumentException("provider rejected request") }
        val second = adapter("p2") { fallbackCalls++; response() }
        val coordinator = ProviderExecutionCoordinator(
            ProviderRouter(ProviderSelectionPolicy(allowRemote = true)),
            RetryPolicy(maxAttempts = 2, initialDelayMillis = 1, maxDelayMillis = 1),
            ProviderFallbackPolicy(allowFallback = true, maximumFallbacks = 1)
        )
        val result = coordinator.execute(
            request, listOf(config, secondConfig), listOf(first, second),
            listOf(health, secondHealth), emptyMap(), repeatSafe = true, nowMillis = { 100 }
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals("p2", (result as ProviderExecutionResult.Success).providerId)
        assertEquals(1, fallbackCalls)
    }

    private fun coordinator(retryable: (Throwable) -> Boolean = { false }) =
        ProviderExecutionCoordinator(
            ProviderRouter(ProviderSelectionPolicy(allowRemote = true)),
            RetryPolicy(maxAttempts = 3, initialDelayMillis = 1, maxDelayMillis = 2),
            ProviderFallbackPolicy(),
            retryable
        )

    private fun adapter(id: String, action: suspend () -> ProviderResponse) =
        object : ProviderAdapter {
            override val providerId = id
            override suspend fun complete(request: ProviderRequest) = action()
        }

    private fun response() = ProviderResponse("ok", 1, 1, 1)
}
