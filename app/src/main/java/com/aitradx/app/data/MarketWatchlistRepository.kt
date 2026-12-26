package com.aitradx.app.data

import com.aitradx.app.AiTradXApplication
import com.aitradx.app.data.local.AiTradXDatabase
import com.aitradx.app.network.BinanceRestClient
import com.aitradx.market.CandleInterval
import com.aitradx.market.MarketSymbol
import com.aitradx.market.MarketBreadthCalculator
import com.aitradx.quant.CrossAssetRiskAnalytics
import com.aitradx.quant.CrossAssetRiskSnapshot
import com.aitradx.quant.PriceObservation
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
    val errorCode: String?,
    val riskHistory: List<PriceObservation> = emptyList()
)

data class MarketWatchlistSnapshot(
    val instruments: List<MarketInstrumentSnapshot>,
    val crossAssetRisk: CrossAssetRiskSnapshot? = null
) {
    private val breadth: com.aitradx.market.MarketBreadthSnapshot
        get() = MarketBreadthCalculator.calculate(
            instruments.map { it.oneMinuteChangePercent },
            minimumCoverage = MINIMUM_BREADTH_COVERAGE
        )

    val validMoveCount: Int get() = breadth.validMoveCount
    val advancingCount: Int get() = breadth.advancingCount
    val decliningCount: Int get() = breadth.decliningCount
    val unchangedCount: Int get() = breadth.unchangedCount
    val breadthPercent: Double? get() = breadth.breadthPercent
    val breadthLabel: String get() = breadth.label

    companion object {
        /** Require at least 60% of the five-symbol watchlist before publishing breadth. */
        const val MINIMUM_BREADTH_COVERAGE = 3
    }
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
        val histories = results
            .filter { it.riskHistory.size >= MINIMUM_RISK_OBSERVATIONS + 1 }
            .associate { it.symbol to it.riskHistory }
        val risk = if (histories.size >= MarketWatchlistSnapshot.MINIMUM_BREADTH_COVERAGE) {
            runCatching {
                CrossAssetRiskAnalytics.calculate(
                    priceHistory = histories,
                    benchmarkSymbol = BENCHMARK_SYMBOL,
                    periodMillis = MINUTE_MILLIS,
                    periodsPerYear = MINUTES_PER_CRYPTO_YEAR,
                    minimumObservations = MINIMUM_RISK_OBSERVATIONS
                )
            }.getOrNull()
        } else null
        return MarketWatchlistSnapshot(results, risk)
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
            symbol, CandleInterval.M1.wireValue, (HISTORY_BARS + 1).toInt()
        )
        val latest = recent.firstOrNull()?.close
        val previous = recent.getOrNull(1)?.close
        val ready = analysis.status == AnalysisDataStatus.READY
        val change = if (ready && latest != null && previous != null && previous > 0.0) {
            ((latest - previous) / previous) * 100.0
        } else null
        val riskHistory = if (ready) {
            recent.asReversed().mapNotNull { row ->
                val close = row.close
                if (close.isFinite() && close > 0.0) {
                    PriceObservation(row.closeTime, close)
                } else null
            }
        } else emptyList()
        MarketInstrumentSnapshot(
            symbol = symbol,
            analysis = analysis,
            lastPrice = latest?.takeIf { it.isFinite() && it > 0.0 && ready },
            oneMinuteChangePercent = change?.takeIf { it.isFinite() },
            errorCode = null,
            riskHistory = riskHistory
        )
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (failure: Exception) {
        MarketInstrumentSnapshot(symbol, null, null, null, failure.javaClass.simpleName)
    }

    companion object {
        const val BENCHMARK_SYMBOL = "BTCUSDT"
        val SYMBOLS = listOf("BTCUSDT", "ETHUSDT", "BNBUSDT", "SOLUSDT", "XRPUSDT")
        private const val HISTORY_BARS = 120L
        private const val MINIMUM_RISK_OBSERVATIONS = 20
        private const val MINUTE_MILLIS = 60_000L
        private const val MINUTES_PER_CRYPTO_YEAR = 365.0 * 24.0 * 60.0
    }
}
