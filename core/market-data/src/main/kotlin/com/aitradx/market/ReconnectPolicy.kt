package com.aitradx.market
data class ReconnectPolicy(val maxAttempts:Int=12,val initialDelayMillis:Long=500,val maxDelayMillis:Long=30_000,val multiplier:Double=1.8) {
 init { require(maxAttempts>0 && initialDelayMillis>0 && maxDelayMillis>=initialDelayMillis && multiplier>=1 && multiplier.isFinite()) }
 fun delay(attempt:Int):Long { require(attempt>=1); var d=initialDelayMillis.toDouble(); repeat(attempt-1){d=(d*multiplier).coerceAtMost(maxDelayMillis.toDouble())}; return d.toLong().coerceAtMost(maxDelayMillis) }
}
