package com.aitradx.provider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class CircuitBreakerTest {
 @Test fun opensAfterThresholdAndAllowsSingleProbe(){
  val b=CircuitBreaker(2,100)
  b.recordFailure(0); b.recordFailure(1)
  assertEquals(BreakerState.OPEN,b.state(50))
  assertFalse(b.allowRequest(50))
  assertTrue(b.allowRequest(101))
  assertFalse(b.allowRequest(102))
  b.recordSuccess()
  assertEquals(BreakerState.CLOSED,b.state(103))
 }
}
