package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class RateOfChangeTest {
 @Test fun computesPercentChange(){ val c=(1..3).map{Candle("X","1m",it.toLong(),it+1L,it.toDouble(),it.toDouble(),it.toDouble(),it.toDouble(),1.0,true,"test")}; assertEquals(200.0,RateOfChange(2).calculate(c)) }
}
