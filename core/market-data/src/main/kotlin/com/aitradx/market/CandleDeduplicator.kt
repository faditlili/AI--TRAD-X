package com.aitradx.market
object CandleDeduplicator {
 fun keepLatestByOpenTime(candles:List<Candle>):List<Candle> = candles.groupBy{it.openTime}.values.map{group->group.maxBy{it.closeTime}}.sortedBy{it.openTime}
}
