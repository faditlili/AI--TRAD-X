package com.aitradx.provider

data class QuotaBudget(
    val maxRequestsPerDay: Int,
    val maxTokensPerDay: Long,
    val maxSpendMicrosPerDay: Long
) {
    init {
        require(maxRequestsPerDay >= 0 && maxTokensPerDay >= 0 && maxSpendMicrosPerDay >= 0)
    }

    fun permits(requestsUsed: Int, tokensUsed: Long, spendUsedMicros: Long): Boolean {
        require(requestsUsed >= 0 && tokensUsed >= 0 && spendUsedMicros >= 0)
        return requestsUsed < maxRequestsPerDay &&
            tokensUsed <= maxTokensPerDay &&
            spendUsedMicros <= maxSpendMicrosPerDay
    }
}
