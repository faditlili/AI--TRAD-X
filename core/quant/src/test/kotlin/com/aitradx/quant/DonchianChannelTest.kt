package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class DonchianChannelTest {
 @Test fun usesWindowHighAndLow() {
  val c=listOf(11.0,13.0,12.0).mapIndexed { i,p ->
   val start=i*60_000L
   Candle("X","1m",start,start+59_999L,p,p+1,p-1,p,1.0,true,"test")
  }
  val d=DonchianChannel(3).calculate(c)!!
  assertEquals(14.0,d.upper); assertEquals(10.0,d.lower)
 }
}