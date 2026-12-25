package com.aitradx.provider
data class RetryPolicy(val maxAttempts:Int=3,val initialDelayMillis:Long=250,val maxDelayMillis:Long=4000,val multiplier:Double=2.0) {
 init { require(maxAttempts>=1); require(initialDelayMillis>0 && maxDelayMillis>=initialDelayMillis); require(multiplier>=1.0 && multiplier.isFinite()) }
 fun delayForAttempt(attempt:Int):Long { require(attempt>=1); var d=initialDelayMillis.toDouble(); repeat(attempt-1){d=(d*multiplier).coerceAtMost(maxDelayMillis.toDouble())}; return d.toLong().coerceAtMost(maxDelayMillis) }
}
