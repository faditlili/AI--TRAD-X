package com.aitradx.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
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
        } else {
            1
        }

        while (attempted.size < maxProviders) {
            val remaining = eligibleConfigs.filterNot { it.id in attempted }
            val selected = router.select(remaining, health, nowMillis())
                ?: return ProviderExecutionResult.Failure(
                    lastFailure ?: ProviderUnavailableException("No healthy eligible provider"),
                    attempted.toList(),
                    fallbacksUsed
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
                    attempted.toList(),
                    fallbacksUsed
                )

            attempted += selected.id
            val adapter = adapterById.getValue(selected.id)
            val attempts = if (repeatSafe) retryPolicy.maxAttempts else 1

            for (attempt in 1..attempts) {
                // Each remote attempt can be billed independently. Never share one reservation
                // across retries or providers, and retain ambiguous attempts for reconciliation.
                val reservation = quotaPolicy.reserve(request, selected.id, attempt)
                    ?: return ProviderExecutionResult.Failure(
                        ProviderQuotaExceededException(selected.id),
                        attempted.toList(),
                        fallbacksUsed
                    )
                try {
                    val response = withTimeout(selected.timeoutMillis) {
                        adapter.complete(request)
                    }
                    if (response.inputTokens == null || response.outputTokens == null) {
                        return ProviderExecutionResult.Failure(
                            ProviderUsageUnavailableException(selected.id),
                            attempted.toList(),
                            fallbacksUsed
                        )
                    }
                    quotaPolicy.settle(reservation, response.inputTokens, response.outputTokens)
                    breaker?.recordSuccess()
                    return ProviderExecutionResult.Success(selected.id, response, attempt)
                } catch (timeout: TimeoutCancellationException) {
                    breaker?.recordFailure(nowMillis())
                    lastFailure = ProviderTimeoutException(selected.id, selected.timeoutMillis, timeout)
                    if (!repeatSafe || attempt == attempts || !retryable(lastFailure)) break
                } catch (cancelled: CancellationException) {
                    breaker?.recordNeutral()
                    throw cancelled
                } catch (failure: Exception) {
                    breaker?.recordFailure(nowMillis())
                    lastFailure = failure
                    if (!repeatSafe || attempt == attempts || !retryable(failure)) break
                }

                delay(retryPolicy.delayForAttempt(attempt))
            }
            // Reservations for failed/ambiguous attempts remain pending for reconciliation.
        }

        return ProviderExecutionResult.Failure(
            lastFailure ?: ProviderUnavailableException("No healthy eligible provider"),
            attempted.toList(),
            fallbacksUsed
        )
    }
}

data class ProviderQuotaPolicy(
    val ledger: QuotaLedger,
    val pricing: TokenPricing,
    val maximumInputTokens: Long
) {
    init { require(maximumInputTokens >= 0) }

    internal fun reserve(
        request: ProviderRequest,
        providerId: String,
        attempt: Int
    ): QuotaLedger.Reservation? {
        require(providerId.isNotBlank() && attempt > 0)
        val maximumOutputTokens = request.maxTokens.toLong()
        val maximumTotalTokens = Math.addExact(maximumInputTokens, maximumOutputTokens)
        val maximumSpend = ProviderCostEstimator.estimate(
            maximumInputTokens, maximumOutputTokens, pricing
        )
        val attemptId = "${request.requestId}:${providerId}:${attempt}"
        return ledger.reserve(attemptId, maximumTotalTokens, maximumSpend)
    }

    internal fun settle(
        reservation: QuotaLedger.Reservation,
        actualInputTokens: Int,
        actualOutputTokens: Int
    ): QuotaLedger.Settlement {
        val actualTotal = Math.addExact(actualInputTokens.toLong(), actualOutputTokens.toLong())
        val actualSpend = ProviderCostEstimator.estimate(
            actualInputTokens.toLong(), actualOutputTokens.toLong(), pricing
        )
        return ledger.settle(reservation, actualTotal, actualSpend)
    }
}

sealed interface ProviderExecutionResult {
    data class Success(
        val providerId: String,
        val response: ProviderResponse,
        val attempts: Int
    ) : ProviderExecutionResult

    data class Failure(
        val cause: Throwable,
        val attemptedProviderIds: List<String> = emptyList(),
        val fallbacksUsed: Int = 0
    ) : ProviderExecutionResult
}

class ProviderTimeoutException(
    providerId: String,
    timeoutMillis: Long,
    cause: Throwable
) : Exception("Provider $providerId timed out after $timeoutMillis ms", cause)

class ProviderUnavailableException(message: String) : Exception(message)
class ProviderQuotaExceededException(providerId: String) :
    Exception("Provider $providerId daily quota reservation was rejected")
class ProviderQuotaConfigurationMissingException(providerId: String) :
    Exception("Provider $providerId has no explicit quota policy")
class ProviderUsageUnavailableException(providerId: String) :
    Exception("Provider $providerId returned no complete token usage; reservation retained")
