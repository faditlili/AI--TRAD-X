package com.aitradx.provider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
class RetryPolicyTest {
 @Test fun delayIsBounded(){ val p=RetryPolicy(4,100,500,2.0); assertEquals(100,p.delayForAttempt(1)); assertEquals(400,p.delayForAttempt(3)); assertEquals(500,p.delayForAttempt(4)) }
 @Test fun rejectsZeroAttempts(){ assertFailsWith<IllegalArgumentException>{RetryPolicy(maxAttempts=0)} }
}
