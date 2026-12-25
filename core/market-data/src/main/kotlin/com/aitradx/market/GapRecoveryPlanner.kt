package com.aitradx.market
object GapRecoveryPlanner {
 fun plan(symbol:MarketSymbol,interval:CandleInterval,sortedCandles:List<Candle>):List<BackfillRequest> {
  if(sortedCandles.size<2) return emptyList()
  val ordered=sortedCandles.sortedBy{it.openTime}
  return ordered.zipWithNext().mapNotNull { (a,b) ->
   val expected=a.openTime+interval.durationMillis
   if(b.openTime>expected) BackfillRequest(symbol,interval,expected,b.openTime,"detected candle gap") else null
  }
 }
}
