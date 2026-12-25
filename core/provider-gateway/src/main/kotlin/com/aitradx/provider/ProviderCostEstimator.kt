package com.aitradx.provider
data class TokenPricing(val inputMicrosPerThousand:Long,val outputMicrosPerThousand:Long) {
 init { require(inputMicrosPerThousand>=0 && outputMicrosPerThousand>=0) }
}
object ProviderCostEstimator {
 fun estimate(inputTokens:Long,outputTokens:Long,pricing:TokenPricing):Long {
  require(inputTokens>=0 && outputTokens>=0)
  val input=Math.multiplyExact(inputTokens,pricing.inputMicrosPerThousand)/1000
  val output=Math.multiplyExact(outputTokens,pricing.outputMicrosPerThousand)/1000
  return Math.addExact(input,output)
 }
}
