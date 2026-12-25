package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
class CandleTimeAlignmentTest {
 @Test fun alignsMinuteOpenTimes(){ assertTrue(CandleTimeAlignment.isAligned(120_000,CandleInterval.M1)); assertEquals(60_000,CandleTimeAlignment.floor(119_999,CandleInterval.M1)) }
}
