package com.aitradx.provider
data class QuotaBudget(val maxRequestsPerDay:Int,val maxTokensPerDay:Long,val maxSpendMicrosPerDay:Long) {
 init { require(maxRequestsPerDay>=0 && maxTokensPerDay>=0 && maxSpendMicrosPerDay>=0) }
 fun permits(requestsUsed:Int,tokensUsed:Long,spendUsedMicros:Long):Boolean = requestsUsed<maxRequestsPerDay && tokensUsed<=maxTokensPerDay && spendUsedMicros<=maxSpendMicrosPerDay
}
