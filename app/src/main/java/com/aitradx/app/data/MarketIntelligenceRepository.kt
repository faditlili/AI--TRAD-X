package com.aitradx.app.data

import com.aitradx.app.data.local.AiTradXDatabase
import com.aitradx.app.data.local.RoomMarketDataSyncPersistence
import com.aitradx.app.network.BinanceClosedCandlePageSource
import com.aitradx.app.network.BinanceRestClient
import com.aitradx.market.Candle
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketDataSyncCoordinator
import com.aitradx.market.MarketSymbol
import com.aitradx.market.StaleDataPolicy
import com.aitradx.strategy.MarketIntelligenceEngine
import com.aitradx.strategy.MarketIntelligenceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads only exchange-verified closed candles. REST catch-up is committed before
 * indicators run, so UI metrics never mix a partial page with an old checkpoint.
 */
class MarketIntelligenceRepository(
    private val database: AiTradXDatabase,
    private val restClient: BinanceRestClient = BinanceRestClient(),
    private val engine: MarketIntelligenceEngine = MarketIntelligenceEngine(
        stalePolicy = StaleDataPolicy(180_000L)
    ),
    private val symbol: MarketSymbol = MarketSymbol("BTCUSDT"),
    private val interval: CandleInterval = CandleInterval.M1,
    private val historyBars: Long = 240L
) {
    init { require(historyBars >= 60L) }

    suspend fun refresh(): MarketIntelligenceSnapshot = withContext(Dispatchers.IO) {
        val exchangeNow = restClient.serverTimeMillis()
        val duration = interval.durationMillis
        val toExclusive = exchangeNow / duration * duration
        val requestedFrom = (toExclusive - Math.multiplyExact(historyBars, duration)).coerceAtLeast(0L)
        val from = requestedFrom - (requestedFrom % duration)

        val coordinator = MarketDataSyncCoordinator(
            source = BinanceClosedCandlePageSource(restClient),
            persistence = RoomMarketDataSyncPersistence(database),
            nowMillis = { exchangeNow }
        )
        coordinator.synchronize(symbol, interval, from, toExclusive)

        val rows = database.marketDao().candlesRange(
            symbol.value, interval.wireValue, from, toExclusive
        )
        val candles = rows.map { row ->
            Candle(
                row.symbol, row.interval, row.openTime, row.closeTime,
                row.open, row.high, row.low, row.close, row.volume,
                row.isClosed, row.source, row.openDecimal, row.highDecimal,
                row.lowDecimal, row.closeDecimal, row.volumeDecimal
            )
        }
        engine.analyze(candles, exchangeNow, exchangeNow)
    }
}
