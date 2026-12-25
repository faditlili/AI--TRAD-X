package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
class CandleDeduplicatorTest {
 private fun c(t:Long,close:Long)=Candle("X","1m",t,close,1.0,1.0,1.0,1.0,1.0,true,"test")
 @Test fun keepsLatestDuplicate(){ val out=CandleDeduplicator.keepLatestByOpenTime(listOf(c(0,1),c(0,2))); assertEquals(2L,out.single().closeTime) }
}
