package com.aitradx.market
import kotlin.test.Test
import kotlin.test.assertEquals
class GapRecoveryPlannerTest {
 private fun c(t:Long)=Candle("BTCUSDT","1m",t,t+59_999,10.0,11.0,9.0,10.0,1.0,true,"test")
 @Test fun createsBackfillOnlyForMissingIntervals(){
  val gaps=GapRecoveryPlanner.plan(MarketSymbol("BTCUSDT"),CandleInterval.M1,listOf(c(0),c(120_000)))
  assertEquals(1,gaps.size); assertEquals(60_000,gaps.single().fromInclusive); assertEquals(120_000,gaps.single().toExclusive)
 }
}
