package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class ChaikinMoneyFlowTest {
 @Test fun zeroRangeDoesNotCreateFalseFlow() {
  val c=(1..2).map { i ->
   val start=(i-1L)*60_000L
   Candle("X","1m",start,start+59_999L,10.0,10.0,10.0,10.0,2.0,true,"test")
  }
  assertEquals(0.0,ChaikinMoneyFlow(2).calculate(c))
 }
}