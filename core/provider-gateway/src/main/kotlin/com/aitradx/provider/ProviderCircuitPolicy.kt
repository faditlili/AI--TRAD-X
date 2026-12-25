package com.aitradx.provider
data class ProviderCircuitPolicy(val failureThreshold:Int=3,val resetAfterMillis:Long=60_000) {
 init { require(failureThreshold>0 && resetAfterMillis>0) }
 fun create()=CircuitBreaker(failureThreshold,resetAfterMillis)
}
