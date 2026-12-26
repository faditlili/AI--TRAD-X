package com.aitradx.provider

import java.math.BigInteger

data class TokenPricing(val inputMicrosPerThousand: Long, val outputMicrosPerThousand: Long) {
    init {
        require(inputMicrosPerThousand >= 0 && outputMicrosPerThousand >= 0)
    }
}

object ProviderCostEstimator {
    private val thousand = BigInteger.valueOf(1_000L)

    fun estimate(inputTokens: Long, outputTokens: Long, pricing: TokenPricing): Long {
        require(inputTokens >= 0 && outputTokens >= 0)
        val input = BigInteger.valueOf(inputTokens)
            .multiply(BigInteger.valueOf(pricing.inputMicrosPerThousand))
            .divide(thousand)
        val output = BigInteger.valueOf(outputTokens)
            .multiply(BigInteger.valueOf(pricing.outputMicrosPerThousand))
            .divide(thousand)
        return input.add(output).longValueExact()
    }
}
