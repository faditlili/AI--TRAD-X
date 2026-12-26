package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
class SimpleMovingAverageTest {
 private fun c(i:Int,p:Double):Candle {
  val start=(i-1L)*60_000L
  return Candle("X","1m",start,start+59_999L,p,p,p,p,1.0,true,"test")
 }
 @Test fun computesClosedWindow(){ assertEquals(2.0,SimpleMovingAverage(2).calculate(listOf(c(1,1.0),c(2,3.0)))) }
 @Test fun refusesInsufficientWindow(){ assertNull(SimpleMovingAverage(3).calculate(listOf(c(1,1.0)))) }
}