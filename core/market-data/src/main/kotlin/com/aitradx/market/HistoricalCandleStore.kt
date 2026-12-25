package com.aitradx.market
interface HistoricalCandleStore {
 suspend fun read(symbol:MarketSymbol,interval:CandleInterval,fromInclusive:Long,toExclusive:Long):List<Candle>
 suspend fun appendValidated(candles:List<Candle>)
}
