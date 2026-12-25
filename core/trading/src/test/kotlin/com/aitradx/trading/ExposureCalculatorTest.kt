package com.aitradx.trading
import kotlin.test.Test
import kotlin.test.assertEquals
class ExposureCalculatorTest {
 @Test fun calculatesGrossNotional(){ val p=Position("p","BTCUSDT",PositionSide.LONG,2.0,100.0,1); assertEquals(240.0,ExposureCalculator.notional(listOf(p),mapOf("BTCUSDT" to 120.0))) }
}
