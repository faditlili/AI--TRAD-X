package com.aitradx.market
interface MarketDataCheckpointStore {
 suspend fun load(symbol:MarketSymbol,interval:CandleInterval):MarketDataCheckpoint?
 suspend fun save(checkpoint:MarketDataCheckpoint)
}
