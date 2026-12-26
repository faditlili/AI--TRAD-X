package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class DonchianChannelTest {
 @Test fun usesWindowHighAndLow() {
  val c=listOf(1.0,3.0,2.0).mapIndexed { i,p ->
   val start=i*60_000L
   Candle("X","1m",start,start+59_999L,p,p+1,p-1,p,1.0,true,"test")
  }
  val d=DonchianChannel(3).calculate(c)!!
  assertEquals(4.0,d.upper); assertEquals(0.0,d.lower)
 }
}