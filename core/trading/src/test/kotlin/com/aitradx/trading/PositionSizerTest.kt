package com.aitradx.trading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
class PositionSizerTest {
 @Test fun sizesFromCashRiskAndStopDistance(){ assertEquals(2.0,PositionSizer.quantity(1000.0,1.0,100.0,95.0)) }
 @Test fun rejectsZeroStopDistance(){ assertNull(PositionSizer.quantity(1000.0,1.0,100.0,100.0)) }
}
