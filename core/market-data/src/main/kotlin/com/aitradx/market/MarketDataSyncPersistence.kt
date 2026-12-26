package com.aitradx.market

/**
 * Durable commit boundary for market synchronization.
 * Implementations must persist each candle page and its matching checkpoint
 * atomically. A checkpoint must never advance without its covered candles.
 */
interface MarketDataSyncPersistence {
    suspend fun loadCheckpoint(symbol: MarketSymbol, interval: CandleInterval): MarketDataCheckpoint?
    suspend fun commitPage(candles: List<Candle>, checkpoint: MarketDataCheckpoint)
}
