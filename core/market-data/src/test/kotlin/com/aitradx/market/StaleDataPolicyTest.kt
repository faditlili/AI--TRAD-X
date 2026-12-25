package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse
class StaleDataPolicyTest {
 @Test fun detectsStaleAndFutureTimestamps(){ val p=StaleDataPolicy(100); assertTrue(p.isStale(0,101)); assertTrue(p.isStale(200,100)); assertFalse(p.isStale(50,100)) }
}
