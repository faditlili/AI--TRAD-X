package com.aitradx.provider
enum class ProviderAvailability { UNKNOWN,HEALTHY,DEGRADED,UNAVAILABLE }
data class ProviderHealth(val providerId:String,val availability:ProviderAvailability,val observedAt:Long,val latencyMillis:Long?,val failureRate:Double) {
 init { require(providerId.isNotBlank() && observedAt>=0); require(latencyMillis==null || latencyMillis>=0); require(failureRate in 0.0..1.0) }
}
