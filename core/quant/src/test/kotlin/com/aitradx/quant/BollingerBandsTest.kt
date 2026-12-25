package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class BollingerBandsTest {
 private fun c(i:Int,p:Double)=Candle("X","1m",i.toLong(),i+1L,p,p,p,p,1.0,true,"test")
 @Test fun constantPricesProduceZeroWidth(){ val b=BollingerBands(3).calculate(listOf(c(1,10.0),c(2,10.0),c(3,10.0)))!!; assertEquals(10.0,b.middle); assertEquals(10.0,b.upper); assertEquals(10.0,b.lower) }
}
