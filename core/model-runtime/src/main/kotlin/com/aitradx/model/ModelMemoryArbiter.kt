package com.aitradx.model
data class ModelLoadDecision(val allowed:Boolean,val budgetBytes:Long,val reason:String)
class ModelMemoryArbiter(private val reserveBytes:Long=512L*1024*1024) {
 init { require(reserveBytes>=0) }
 fun decide(availableBytes:Long,artifactBytes:Long,allowGpu:Boolean):ModelLoadDecision {
  if(availableBytes<0 || artifactBytes<=0) return ModelLoadDecision(false,0,"invalid memory observation")
  val budget=(availableBytes-reserveBytes).coerceAtLeast(0)
  if(artifactBytes>budget) return ModelLoadDecision(false,budget,"model exceeds available runtime budget")
  if(!allowGpu && artifactBytes>budget/2) return ModelLoadDecision(false,budget/2,"CPU-only fallback budget exceeded")
  return ModelLoadDecision(true,budget,"within conservative memory budget")
 }
}
