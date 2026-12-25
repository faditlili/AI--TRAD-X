package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
class CandleIntervalTest {
 @Test fun parsesSupportedIntervals(){ assertEquals(CandleInterval.M5,CandleInterval.fromWire("5m")) }
 @Test fun rejectsUnknownIntervals(){ assertNull(CandleInterval.fromWire("5M")) }
}
