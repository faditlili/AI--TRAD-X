package com.aitradx.app.data

import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.local.AiTradXDatabase
import com.aitradx.app.network.BinanceRestClient
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketSymbol
import com.aitradx.strategy.AnalysisDataStatus
import com.aitradx.strategy.MarketIntelligenceSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class MarketInstrumentSnapshot(
    val symbol: String,
    val analysis: MarketIntelligenceSnapshot?,
    val lastPrice: Double?,
    val oneMinuteChangePercent: Double?,
    val errorCode: String?
)

data class MarketWatchlistSnapshot(val instruments: List<MarketInstrumentSnapshot>) {
    val validMoveCount: Int
        get() = instruments.count { it.oneMinuteChangePercent != null }
    val advancingCount: Int
        get() = instruments.count { (it.oneMinuteChangePercent ?: 0.0) > 0.0 }
    val decliningCount: Int
        get() = instruments.count { (it.oneMinuteChangePercent ?: 0.0) < 0.0 }
    val unchangedCount: Int
        get() = validMoveCount - advancingCount - decliningCount
    val breadthPercent: Double?
        get() = validMoveCount.takeIf { it > 0 }?.let {
            advancingCount.toDouble() / it.toDouble() * 100.0
        }
    val breadthLabel: String
        get() = if (validMoveCount == 0) "Awaiting verified multi-market data"
        else "$advancingCount advancing · $decliningCount declining · 1m"
}

/** Multi-symbol closed-candle watchlist; each instrument is independently validated and persisted. */
class MarketWatchlistRepository(
    application: AiTradXApplication,
    private val restClient: BinanceRestClient = BinanceRestClient(),
    private val providedDatabase: AiTradXDatabase? = null
) {
    private val databaseFuture = application.database()

    suspend fun refresh(): MarketWatchlistSnapshot {
        val database = providedDatabase ?: withContext(Dispatchers.IO) { databaseFuture.get() }
        val results = coroutineScope {
            SYMBOLS.map { symbol ->
                async(Dispatchers.IO) { refreshInstrument(database, symbol) }
            }.awaitAll()
        }
        return MarketWatchlistSnapshot(results)
    }

    private suspend fun refreshInstrument(
        database: AiTradXDatabase,
        symbol: String
    ): MarketInstrumentSnapshot = try {
        val analysis = MarketIntelligenceRepository(
            database = database,
            restClient = restClient,
            symbol = MarketSymbol(symbol),
            historyBars = HISTORY_BARS
        ).refresh()
        val recent = database.marketDao().latestClosedCandles(
            symbol, CandleInterval.M1.wireValue, 2
        )
        val latest = recent.firstOrNull()?.close
        val previous = recent.getOrNull(1)?.close
        val change = if (
            analysis.status == AnalysisDataStatus.READY &&
            latest != null && previous != null && previous > 0.0
        ) ((latest - previous) / previous) * 100.0 else null
        MarketInstrumentSnapshot(
            symbol = symbol,
            analysis = analysis,
            lastPrice = latest?.takeIf { it.isFinite() && it > 0.0 },
            oneMinuteChangePercent = change?.takeIf { it.isFinite() },
            errorCode = null
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        MarketInstrumentSnapshot(symbol, null, null, null, failure.javaClass.simpleName)
    }

    companion object {
        val SYMBOLS = listOf("BTCUSDT", "ETHUSDT", "BNBUSDT", "SOLUSDT", "XRPUSDT")
        private const val HISTORY_BARS = 120L
    }
}
