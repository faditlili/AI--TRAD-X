package com.aitradx.provider

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

/**
 * Executes advisory, read-only model completions. Repeating a request is opt-in because
 * remote providers may bill each attempt even when the caller sees only one response.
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
        nowMillis: () -> Long = { System.currentTimeMillis() }
    ): ProviderExecutionResult {
        require(configs.map { it.id }.distinct().size == configs.size) { "Duplicate provider configuration" }
        require(adapters.map { it.providerId }.distinct().size == adapters.size) { "Duplicate provider adapter" }
        require(breakers.keys.all { id -> configs.any { it.id == id } }) { "Unknown circuit breaker provider" }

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
            attempted += selected.id
            val adapter = adapterById.getValue(selected.id)
            val attempts = if (repeatSafe) retryPolicy.maxAttempts else 1

            for (attempt in 1..attempts) {
                try {
                    val response = withTimeout(selected.timeoutMillis) {
                        adapter.complete(request)
                    }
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
        }

        return ProviderExecutionResult.Failure(
            lastFailure ?: ProviderUnavailableException("No healthy eligible provider"),
            attempted.toList(),
            fallbacksUsed
        )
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
