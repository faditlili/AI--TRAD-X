package com.aitradx.provider
class ProviderRouter(private val policy:ProviderSelectionPolicy) {
 fun select(configs:List<ProviderConfig>,health:List<ProviderHealth>):ProviderConfig? {
  if(!policy.allowRemote) return null
  val status=health.associateBy{it.providerId}
  return configs.asSequence().filter{it.enabled}.filter{it.timeoutMillis<=policy.maxLatencyMillis}
   .filter { val h=status[it.id]; h?.availability==ProviderAvailability.HEALTHY && h.failureRate<=policy.maxFailureRate && (h.latencyMillis?:Long.MAX_VALUE)<=policy.maxLatencyMillis }
   .sortedBy { status[it.id]?.latencyMillis ?: Long.MAX_VALUE }.firstOrNull()
 }
}
