package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class StochasticOscillatorTest {
 @Test fun returnsNeutralMidpointForFlatRange() {
  val c=(1..5).map { i ->
   val start=(i-1L)*60_000L
   Candle("X","1m",start,start+59_999L,10.0,10.0,10.0,10.0,1.0,true,"test")
  }
  assertEquals(50.0,StochasticOscillator(3,2).calculate(c)?.percentK)
 }
}