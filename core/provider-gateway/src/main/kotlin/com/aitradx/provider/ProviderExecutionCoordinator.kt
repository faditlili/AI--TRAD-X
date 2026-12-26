package com.aitradx.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeout

/**
 * Executes advisory, read-only model completions. Every remote attempt must have an
 * explicit quota policy. Retries are separately reserved because providers may bill each attempt.
 */
class ProviderExecutionCoordinator(
    private val router: ProviderRouter,
    private val retryPolicy: RetryPolicy = RetryPolicy(),
    private val fallbackPolicy: ProviderFallbackPolicy = ProviderFallbackPolicy(),
    private val retryable: (Throwable) -> Boolean = { false }
) {
    suspend fun execute(
        request: ProviderRequest,
        configs: List<ProviderConfig>,
        adapters: List<ProviderAdapter>,
        health: List<ProviderHealth>,
        breakers: Map<String, CircuitBreaker>,
        repeatSafe: Boolean = false,
        nowMillis: () -> Long = { System.currentTimeMillis() },
        quotaPolicies: Map<String, ProviderQuotaPolicy> = emptyMap()
    ): ProviderExecutionResult {
        require(configs.map { it.id }.distinct().size == configs.size) { "Duplicate provider configuration" }
        require(adapters.map { it.providerId }.distinct().size == adapters.size) { "Duplicate provider adapter" }
        require(breakers.keys.all { id -> configs.any { it.id == id } }) { "Unknown circuit breaker provider" }
        require(quotaPolicies.keys.all { id -> configs.any { it.id == id } }) { "Unknown quota policy provider" }

        val adapterById = adapters.associateBy { it.providerId }
        val eligibleConfigs = configs.filter { it.enabled && adapterById.containsKey(it.id) }
        val attempted = linkedSetOf<String>()
        var lastFailure: Throwable? = null
        var fallbacksUsed = 0
        val maxProviders = if (repeatSafe && fallbackPolicy.allowFallback) {
            1 + fallbackPolicy.maximumFallbacks
        } else 1

        while (attempted.size < maxProviders) {
            val remaining = eligibleConfigs.filterNot { it.id in attempted }
            val selected = router.select(remaining, health, nowMillis())
                ?: return ProviderExecutionResult.Failure(
                    lastFailure ?: ProviderUnavailableException("No healthy eligible provider"),
                    attempted.toList(), fallbacksUsed
                )

            if (attempted.isNotEmpty()) fallbacksUsed++
            val breaker = breakers[selected.id]
            if (breaker != null && !breaker.allowRequest(nowMillis())) {
                attempted += selected.id
                continue
            }
            val quotaPolicy = quotaPolicies[selected.id]
                ?: return ProviderExecutionResult.Failure(
                    ProviderQuotaConfigurationMissingException(selected.id),
                    attempted.toList(), fallbacksUsed
                )

            attempted += selected.id
            val adapter = adapterById.getValue(selected.id)
            val attempts = if (repeatSafe) retryPolicy.maxAttempts else 1

            for (attempt in 1..attempts) {
                val reservation = quotaPolicy.reserve(request, selected.id, selected.model, attempt)
                if (reservation == null) {
                    // No provider call occurred. Release a HALF_OPEN probe neutrally,
                    // without recording a provider failure or resetting its cooldown.
                    breaker?.recordNeutral()
                    lastFailure = ProviderQuotaExceededException(selected.id)
                    break
                }

                val response = try {
                    withTimeout(selected.timeoutMillis) { adapter.complete(request) }
                } catch (timeout: TimeoutCancellationException) {
                    // A parent/job timeout is caller cancellation, not a provider timeout.
                    if (!currentCoroutineContext().isActive) {
                        breaker?.recordNeutral()
                        throw timeout
                    }
                    breaker?.recordFailure(nowMillis())
                    val timeoutFailure = ProviderTimeoutException(selected.id, selected.timeoutMillis, timeout)
                    lastFailure = timeoutFailure
                    if (!repeatSafe || attempt == attempts || !retryable(timeoutFailure)) break
                    delay(retryPolicy.delayForAttempt(attempt))
                    continue
                } catch (cancelled: CancellationException) {
                    breaker?.recordNeutral()
                    throw cancelled
                } catch (failure: Exception) {
                    breaker?.recordFailure(nowMillis())
                    lastFailure = failure
                    if (!repeatSafe || attempt == attempts || !retryable(failure)) break
                    delay(retryPolicy.delayForAttempt(attempt))
                    continue
                }

                if (response.inputTokens == null || response.outputTokens == null) {
                    return ProviderExecutionResult.Failure(
                        ProviderUsageUnavailableException(selected.id),
                        attempted.toList(), fallbacksUsed
                    )
                }

                // Settlement is deliberately outside the adapter catch/retry block:
                // a local persistence error must never trigger a second paid provider call.
                val settlement = try {
                    quotaPolicy.settle(reservation, response.inputTokens, response.outputTokens, nowMillis())
                } catch (failure: Exception) {
                    return ProviderExecutionResult.Failure(
                        ProviderQuotaSettlementException(selected.id, failure),
                        attempted.toList(), fallbacksUsed
                    )
                }
                if (settlement == ProviderQuotaSettlement.UNKNOWN_RESERVATION ||
                    settlement == ProviderQuotaSettlement.ALREADY_FINAL
                ) {
                    return ProviderExecutionResult.Failure(
                        ProviderQuotaSettlementException(selected.id),
                        attempted.toList(), fallbacksUsed
                    )
                }
                breaker?.recordSuccess()
                return ProviderExecutionResult.Success(selected.id, response, attempt)
            }
        }

        return ProviderExecutionResult.Failure(
            lastFailure ?: ProviderUnavailableException("No healthy eligible provider"),
            attempted.toList(), fallbacksUsed
        )
    }
}

class ProviderQuotaPolicy(
    private val store: ProviderQuotaReservationStore,
    private val budget: QuotaBudget,
    private val pricing: TokenPricing,
    private val maximumInputTokens: Long,
    private val dayKey: String,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    init {
        require(maximumInputTokens >= 0)
        require(dayKey.isNotBlank())
    }

    constructor(
        ledger: QuotaLedger,
        pricing: TokenPricing,
        maximumInputTokens: Long
    ) : this(
        InMemoryProviderQuotaReservationStore(ledger),
        ledger.budget,
        pricing,
        maximumInputTokens,
        ledger.dayKey
    )

    internal suspend fun reserve(
        request: ProviderRequest,
        providerId: String,
        modelId: String,
        attempt: Int
    ): ProviderQuotaReservation? {
        require(providerId.isNotBlank() && modelId.isNotBlank() && attempt > 0)
        val maximumOutputTokens = request.maxTokens.toLong()
        val maximumTotalTokens = Math.addExact(maximumInputTokens, maximumOutputTokens)
        val maximumSpend = ProviderCostEstimator.estimate(maximumInputTokens, maximumOutputTokens, pricing)
        val reservation = ProviderQuotaReservation(
            reservationId = listOf(request.requestId, providerId, modelId, attempt.toString())
                .joinToString("|") { "${it.length}:$it" },
            requestId = request.requestId,
            providerId = providerId,
            modelId = modelId,
            dayKey = dayKey,
            attempt = attempt,
            reservedTokens = maximumTotalTokens,
            reservedSpendMicros = maximumSpend,
            createdAtMillis = clockMillis().coerceAtLeast(0)
        )
        return if (store.reserve(reservation, budget)) reservation else null
    }

    internal suspend fun settle(
        reservation: ProviderQuotaReservation,
        actualInputTokens: Int,
        actualOutputTokens: Int,
        nowMillis: Long
    ): ProviderQuotaSettlement {
        val actualTotal = Math.addExact(actualInputTokens.toLong(), actualOutputTokens.toLong())
        val actualSpend = ProviderCostEstimator.estimate(
            actualInputTokens.toLong(), actualOutputTokens.toLong(), pricing
        )
        return store.settle(
            reservation.reservationId, actualTotal, actualSpend,
            nowMillis.coerceAtLeast(0), budget
        )
    }
}

sealed interface ProviderExecutionResult {
    data class Success(val providerId: String, val response: ProviderResponse, val attempts: Int) : ProviderExecutionResult
    data class Failure(
        val cause: Throwable,
        val attemptedProviderIds: List<String> = emptyList(),
        val fallbacksUsed: Int = 0
    ) : ProviderExecutionResult
}

class ProviderTimeoutException(providerId: String, timeoutMillis: Long, cause: Throwable) :
    Exception("Provider $providerId timed out after $timeoutMillis ms", cause)
class ProviderUnavailableException(message: String) : Exception(message)
class ProviderQuotaExceededException(providerId: String) :
    Exception("Provider $providerId daily quota reservation was rejected")
class ProviderQuotaConfigurationMissingException(providerId: String) :
    Exception("Provider $providerId has no explicit quota policy")
class ProviderUsageUnavailableException(providerId: String) :
    Exception("Provider $providerId returned no complete token usage; reservation retained")
class ProviderQuotaSettlementException(providerId: String, cause: Throwable? = null) :
    Exception("Provider $providerId response was received but quota settlement failed; no retry was attempted", cause)
