package com.aitradx.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertFailsWith

class ProviderExecutionCoordinatorTest {
    private val request = ProviderRequest("analysis", 64, "req-1")
    private val config = ProviderConfig("p1", "https://example.com/v1", "model", true, 100)
    private val health = ProviderHealth("p1", ProviderAvailability.HEALTHY, 100, 10, 0.0)

    @Test
    fun executesSelectedProviderOnceByDefault(): Unit = runBlocking {
        var calls = 0
        val adapter = adapter("p1") { calls++; response() }
        val result = coordinator().execute(request, listOf(config), listOf(adapter), listOf(health), emptyMap(), nowMillis = { 100 }, quotaPolicies = policies("p1"))
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals(1, calls)
        assertEquals(1, (result as ProviderExecutionResult.Success).attempts)
    }

    @Test
    fun requiresExplicitQuotaPolicyBeforeDispatch(): Unit = runBlocking {
        var calls = 0
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter("p1") { calls++; response() }),
            listOf(health), emptyMap(), nowMillis = { 100 }
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderQuotaConfigurationMissingException>((result as ProviderExecutionResult.Failure).cause)
        assertEquals(0, calls)
    }

    @Test
    fun reservesQuotaBeforeDispatchAndSettlesActualUsage(): Unit = runBlocking {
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
    fun rejectsQuotaBeforeCallingProvider(): Unit = runBlocking {
        val ledger = QuotaLedger(QuotaBudget(0, 0, 0), "day")
        var calls = 0
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter("p1") { calls++; response() }), listOf(health), emptyMap(),
            nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to ProviderQuotaPolicy(ledger, TokenPricing(1, 1), 20))
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderQuotaExceededException>((result as ProviderExecutionResult.Failure).cause)
        assertEquals(0, calls)
    }

    @Test
    fun exhaustedQuotaFallsBackBeforeDispatchWhenRepeatSafe(): Unit = runBlocking {
        var firstCalls = 0
        var secondCalls = 0
        val firstConfig = config.copy(timeoutMillis = 100)
        val secondConfig = config.copy(id = "p2")
        val secondHealth = health.copy(providerId = "p2", latencyMillis = 20)
        val firstAdapter = adapter("p1") { firstCalls++; response() }
        val secondAdapter = adapter("p2") { secondCalls++; response() }
        val exhausted = ProviderQuotaPolicy(QuotaLedger(QuotaBudget(0, 0, 0), "day"), TokenPricing(1, 1), 20)
        val available = ProviderQuotaPolicy(QuotaLedger(QuotaBudget(10, 1_000, 1_000), "day"), TokenPricing(1, 1), 20)
        val fallbackCoordinator = ProviderExecutionCoordinator(
            ProviderRouter(ProviderSelectionPolicy(allowRemote = true)),
            RetryPolicy(maxAttempts = 2, initialDelayMillis = 1, maxDelayMillis = 1),
            ProviderFallbackPolicy(allowFallback = true, maximumFallbacks = 1)
        )
        val result = fallbackCoordinator.execute(
            request, listOf(firstConfig, secondConfig), listOf(firstAdapter, secondAdapter),
            listOf(health, secondHealth), emptyMap(), repeatSafe = true, nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to exhausted, "p2" to available)
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals("p2", (result as ProviderExecutionResult.Success).providerId)
        assertEquals(0, firstCalls)
        assertEquals(1, secondCalls)
    }

    @Test
    fun quotaExhaustionDoesNotFallbackWhenDisabledOrNotRepeatSafe(): Unit = runBlocking {
        val firstConfig = config.copy(timeoutMillis = 100)
        val secondConfig = config.copy(id = "p2")
        val secondHealth = health.copy(providerId = "p2", latencyMillis = 20)
        var firstCalls = 0
        var secondCalls = 0
        val exhausted = ProviderQuotaPolicy(QuotaLedger(QuotaBudget(0, 0, 0), "day"), TokenPricing(1, 1), 20)
        val available = ProviderQuotaPolicy(QuotaLedger(QuotaBudget(10, 1_000, 1_000), "day"), TokenPricing(1, 1), 20)
        val fallbackCoordinator = ProviderExecutionCoordinator(
            ProviderRouter(ProviderSelectionPolicy(allowRemote = true)),
            RetryPolicy(maxAttempts = 2, initialDelayMillis = 1, maxDelayMillis = 1),
            ProviderFallbackPolicy(allowFallback = true, maximumFallbacks = 1)
        )
        val noFallbackCoordinator = ProviderExecutionCoordinator(
            ProviderRouter(ProviderSelectionPolicy(allowRemote = true)),
            RetryPolicy(maxAttempts = 2, initialDelayMillis = 1, maxDelayMillis = 1),
            ProviderFallbackPolicy(allowFallback = false, maximumFallbacks = 1)
        )
        val disabled = noFallbackCoordinator.execute(
            request, listOf(firstConfig, secondConfig),
            listOf(adapter("p1") { firstCalls++; response() }, adapter("p2") { secondCalls++; response() }),
            listOf(health, secondHealth), emptyMap(), repeatSafe = true, nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to exhausted, "p2" to available)
        )
        assertIs<ProviderExecutionResult.Failure>(disabled)
        assertIs<ProviderQuotaExceededException>((disabled as ProviderExecutionResult.Failure).cause)
        assertEquals(0, firstCalls)
        assertEquals(0, secondCalls)
        val unsafe = fallbackCoordinator.execute(
            request, listOf(firstConfig, secondConfig),
            listOf(adapter("p1") { firstCalls++; response() }, adapter("p2") { secondCalls++; response() }),
            listOf(health, secondHealth), emptyMap(), repeatSafe = false, nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to exhausted, "p2" to available)
        )
        assertIs<ProviderExecutionResult.Failure>(unsafe)
        assertIs<ProviderQuotaExceededException>((unsafe as ProviderExecutionResult.Failure).cause)
        assertEquals(0, firstCalls)
        assertEquals(0, secondCalls)
    }

    @Test
    fun allProvidersExhaustedReturnsQuotaFailureWithoutDispatch(): Unit = runBlocking {
        val secondConfig = config.copy(id = "p2")
        val secondHealth = health.copy(providerId = "p2", latencyMillis = 20)
        var calls = 0
        val exhaustedPolicies = mapOf(
            "p1" to ProviderQuotaPolicy(QuotaLedger(QuotaBudget(0, 0, 0), "day"), TokenPricing(1, 1), 20),
            "p2" to ProviderQuotaPolicy(QuotaLedger(QuotaBudget(0, 0, 0), "day"), TokenPricing(1, 1), 20)
        )
        val fallbackCoordinator = ProviderExecutionCoordinator(
            ProviderRouter(ProviderSelectionPolicy(allowRemote = true)),
            RetryPolicy(maxAttempts = 2, initialDelayMillis = 1, maxDelayMillis = 1),
            ProviderFallbackPolicy(allowFallback = true, maximumFallbacks = 1)
        )
        val result = fallbackCoordinator.execute(
            request, listOf(config, secondConfig),
            listOf(adapter("p1") { calls++; response() }, adapter("p2") { calls++; response() }),
            listOf(health, secondHealth), emptyMap(), repeatSafe = true, nowMillis = { 100 },
            quotaPolicies = exhaustedPolicies
        )
        val failure = assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderQuotaExceededException>(failure.cause)
        assertEquals(listOf("p1", "p2"), failure.attemptedProviderIds)
        assertEquals(1, failure.fallbacksUsed)
        assertEquals(0, calls)
    }

    @Test
    fun quotaRejectionReleasesHalfOpenProbeWithoutRecordingFailure(): Unit = runBlocking {
        val breaker = CircuitBreaker(1, 10)
        breaker.recordFailure(0)
        var calls = 0
        val exhausted = ProviderQuotaPolicy(
            QuotaLedger(QuotaBudget(0, 0, 0), "day"), TokenPricing(1, 1), 20
        )
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter("p1") { calls++; response() }),
            listOf(health), mapOf("p1" to breaker), nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to exhausted)
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderQuotaExceededException>((result as ProviderExecutionResult.Failure).cause)
        assertEquals(0, calls)
        assertEquals(BreakerState.HALF_OPEN, breaker.state(100))
        kotlin.test.assertTrue(breaker.allowRequest(100))
    }

    @Test
    fun retainsReservationWhenProviderUsageIsUnknown(): Unit = runBlocking {
        val ledger = QuotaLedger(QuotaBudget(2, 100, 10_000), "day")
        val result = coordinator().execute(
            request, listOf(config), listOf(adapter("p1") { ProviderResponse("ok", null, null, 1) }),
            listOf(health), emptyMap(), nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to ProviderQuotaPolicy(ledger, TokenPricing(1, 1), 20))
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderUsageUnavailableException>((result as ProviderExecutionResult.Failure).cause)
        assertEquals(1, ledger.snapshot().pendingRequests)
        assertEquals(84, ledger.snapshot().reservedTokens)
    }

    @Test
    fun retriesReserveEachPotentiallyBillableAttemptSeparately(): Unit = runBlocking {
        val ledger = QuotaLedger(QuotaBudget(5, 500, 50_000), "day")
        var calls = 0
        val adapter = adapter("p1") {
            calls++
            if (calls == 1) throw IllegalStateException("temporary")
            response()
        }
        val result = coordinator(retryable = { it is IllegalStateException }).execute(
            request, listOf(config), listOf(adapter), listOf(health), emptyMap(),
            repeatSafe = true, nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to ProviderQuotaPolicy(ledger, TokenPricing(1, 1), 20))
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals(2, calls)
        assertEquals(2, ledger.snapshot().pendingRequests + ledger.snapshot().committedRequests)
        assertEquals(1, ledger.snapshot().committedRequests)
        assertEquals(1, ledger.snapshot().pendingRequests)
    }

    @Test
    fun doesNotRetryPermanentFailure(): Unit = runBlocking {
        var calls = 0
        val result = coordinator(retryable = { it is IllegalStateException }).execute(
            request, listOf(config), listOf(adapter("p1") { calls++; throw IllegalArgumentException("invalid request") }),
            listOf(health), emptyMap(), repeatSafe = true, nowMillis = { 100 }, quotaPolicies = policies("p1")
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertEquals(1, calls)
    }

    @Test
    fun propagatesCallerCancellationAndReleasesHalfOpenProbe(): Unit = runBlocking {
        val breaker = CircuitBreaker(1, 10)
        breaker.recordFailure(0)
        assertFailsWith<CancellationException> {
            coordinator().execute(
                request, listOf(config), listOf(adapter("p1") { throw CancellationException("caller cancelled") }),
                listOf(health), mapOf("p1" to breaker), nowMillis = { 100 }, quotaPolicies = policies("p1")
            )
        }
        assertEquals(BreakerState.HALF_OPEN, breaker.state(100))
        kotlin.test.assertTrue(breaker.allowRequest(100))
    }


    @Test
    fun parentTimeoutRemainsCallerCancellationAndReleasesProbe(): Unit = runBlocking {
        val breaker = CircuitBreaker(1, 10)
        breaker.recordFailure(0)
        assertFailsWith<TimeoutCancellationException> {
            withTimeout(25) {
                coordinator().execute(
                    request,
                    listOf(config.copy(timeoutMillis = 1_000)),
                    listOf(adapter("p1") { delay(1_000); response() }),
                    listOf(health),
                    mapOf("p1" to breaker),
                    nowMillis = { 100 },
                    quotaPolicies = policies("p1")
                )
            }
        }
        assertEquals(BreakerState.HALF_OPEN, breaker.state(100))
        kotlin.test.assertTrue(breaker.allowRequest(100))
    }

    @Test
    fun timeoutIsReportedAsProviderFailure(): Unit = runBlocking {
        val slowConfig = config.copy(timeoutMillis = 5)
        val result = coordinator().execute(
            request, listOf(slowConfig), listOf(adapter("p1") { delay(100); response() }),
            listOf(health), emptyMap(), nowMillis = { 100 }, quotaPolicies = policies("p1")
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderTimeoutException>((result as ProviderExecutionResult.Failure).cause)
    }

    @Test
    fun fallsBackOnlyWhenExplicitlyEnabledAndRepeatSafe(): Unit = runBlocking {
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
            listOf(health, secondHealth), emptyMap(), repeatSafe = true, nowMillis = { 100 },
            quotaPolicies = policies("p1", "p2")
        )
        assertIs<ProviderExecutionResult.Success>(result)
        assertEquals("p2", (result as ProviderExecutionResult.Success).providerId)
        assertEquals(1, fallbackCalls)
    }


    @Test
    fun settlementFailureNeverRetriesSuccessfulProviderCall(): Unit = runBlocking {
        var calls = 0
        val store = object : ProviderQuotaReservationStore {
            override suspend fun reserve(
                reservation: ProviderQuotaReservation,
                budget: QuotaBudget
            ) = true

            override suspend fun settle(
                reservationId: String,
                actualTokens: Long,
                actualSpendMicros: Long,
                updatedAtMillis: Long,
                budget: QuotaBudget
            ): ProviderQuotaSettlement {
                throw IllegalStateException("database unavailable")
            }
        }
        val policy = ProviderQuotaPolicy(
            store, QuotaBudget(10, 10_000, 10_000),
            TokenPricing(1, 1), 100, "test-day"
        )
        val result = coordinator(retryable = { true }).execute(
            request, listOf(config), listOf(adapter("p1") { calls++; response() }),
            listOf(health), emptyMap(), repeatSafe = true, nowMillis = { 100 },
            quotaPolicies = mapOf("p1" to policy)
        )
        assertIs<ProviderExecutionResult.Failure>(result)
        assertIs<ProviderQuotaSettlementException>((result as ProviderExecutionResult.Failure).cause)
        assertEquals(1, calls)
    }


    @Test
    fun reservationIdentityIncludesModelWhenRequestAndProviderAreTheSame(): Unit = runBlocking {
        val budget = QuotaBudget(3, 1_000, 1_000)
        val store = InMemoryProviderQuotaReservationStore(QuotaLedger(budget, "test-day"))
        val policy = ProviderQuotaPolicy(store, budget, TokenPricing(1, 1), 10, "test-day")

        val first = policy.reserve(request, "p1", "model-a", 1)
        val second = policy.reserve(request, "p1", "model-b", 1)

        check(first != null && second != null)
        kotlin.test.assertNotEquals(first.reservationId, second.reservationId)
        assertEquals("model-a", first.modelId)
        assertEquals("model-b", second.modelId)
    }

    private fun policies(vararg ids: String): Map<String, ProviderQuotaPolicy> =
        ids.associateWith {
            ProviderQuotaPolicy(
                QuotaLedger(QuotaBudget(100, 1_000_000, 1_000_000_000), "test-day"),
                TokenPricing(1, 1),
                100_000
            )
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
