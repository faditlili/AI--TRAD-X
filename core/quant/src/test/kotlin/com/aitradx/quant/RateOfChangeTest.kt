package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class RateOfChangeTest {
 @Test fun computesPercentChange() {
  val c=(1..3).map { i ->
   val start=(i-1L)*60_000L
   Candle("X","1m",start,start+59_999L,i.toDouble(),i.toDouble(),i.toDouble(),i.toDouble(),1.0,true,"test")
  }
  assertEquals(200.0,RateOfChange(2).calculate(c))
 }
}