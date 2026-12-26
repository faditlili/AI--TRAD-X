package com.aitradx.strategy

import com.aitradx.market.Candle
import com.aitradx.market.CandleSeriesValidator
import com.aitradx.market.StaleDataPolicy
import com.aitradx.quant.AverageDirectionalIndex
import com.aitradx.quant.AverageTrueRange
import com.aitradx.quant.BollingerBands
import com.aitradx.quant.ChaikinMoneyFlow
import com.aitradx.quant.ExponentialMovingAverage
import com.aitradx.quant.IndicatorValue
import com.aitradx.quant.Macd
import com.aitradx.quant.MarketRegimeClassifier
import com.aitradx.quant.RelativeStrengthIndex
import com.aitradx.quant.RollingVolatility
import com.aitradx.quant.SimpleMovingAverage
import com.aitradx.quant.VolumeWeightedAveragePrice

enum class AnalysisDataStatus { READY, EMPTY, INVALID, STALE, FUTURE_DATED, INSUFFICIENT_HISTORY }

data class MarketIntelligenceSnapshot(
    val symbol: String,
    val interval: String,
    val asOfMillis: Long,
    val receivedAtMillis: Long,
    val candleCount: Int,
    val status: AnalysisDataStatus,
    val indicators: List<IndicatorValue>,
    val macdLine: Double?,
    val macdSignal: Double?,
    val macdHistogram: Double?,
    val bollingerLower: Double?,
    val bollingerMiddle: Double?,
    val bollingerUpper: Double?,
    val regime: com.aitradx.quant.MarketRegimeResult,
    val confluence: ConfluenceResult,
    val reasons: List<String>
) {
    init {
        require(symbol.isNotBlank() && interval.isNotBlank())
        require(asOfMillis >= 0 && receivedAtMillis >= 0 && candleCount >= 0)
        require(indicators.map { it.name }.distinct().size == indicators.size)
    }

    val isActionable: Boolean
        get() = status == AnalysisDataStatus.READY &&
            regime.regime != com.aitradx.quant.MarketRegime.UNCLASSIFIED &&
            confluence.direction != Direction.NEUTRAL &&
            confluence.blockedReasons.isEmpty()
}

/**
 * Single orchestration point for closed-candle indicators, regime detection and
 * strategy confluence. It is advisory only; it never creates or submits orders.
 */
class MarketIntelligenceEngine(
    private val strategies: List<Strategy> = listOf(
        TrendContinuationStrategy(),
        BreakoutStrategy(20),
        RsiThresholdStrategy()
    ),
    private val stalePolicy: StaleDataPolicy = StaleDataPolicy(120_000L)
) {
    private val regimeClassifier = MarketRegimeClassifier()
    private val confluenceEngine = ConfluenceEngine(
        strategies = strategies,
        config = ConfluenceConfig(
            minimumAgreement = 2,
            minimumDirectionalScore = 0.60,
            maximumDataAgeMillis = stalePolicy.maxAgeMillis,
            requireTrendAlignment = true
        )
    )

    init { require(strategies.isNotEmpty()) }

    fun analyze(
        candles: List<Candle>,
        receivedAtMillis: Long,
        nowMillis: Long
    ): MarketIntelligenceSnapshot {
        require(receivedAtMillis >= 0 && nowMillis >= 0)
        val first = candles.firstOrNull()
        val symbol = first?.symbol ?: "UNKNOWN"
        val interval = first?.interval ?: "UNKNOWN"
        val latest = candles.filter { it.isClosed }.maxOfOrNull { it.closeTime } ?: 0L
        val emptyRegime = regimeClassifier.classify(emptyList())
        fun result(
            status: AnalysisDataStatus,
            indicators: List<IndicatorValue> = emptyList(),
            reason: String,
            regime: com.aitradx.quant.MarketRegimeResult = emptyRegime,
            confluence: ConfluenceResult = blocked(symbol, reason)
        ) = MarketIntelligenceSnapshot(
            symbol, interval, latest, receivedAtMillis, candles.size, status,
            indicators, null, null, null, null, null, null,
            regime, confluence, listOf(reason)
        )

        if (candles.isEmpty()) return result(AnalysisDataStatus.EMPTY, reason = "no candle history")
        val validation = CandleSeriesValidator.validateClosedSeries(candles)
        if (validation != null) return result(AnalysisDataStatus.INVALID, reason = validation)
        if (latest > nowMillis) return result(AnalysisDataStatus.FUTURE_DATED, reason = "latest closed candle is future-dated")
        if (stalePolicy.isStale(receivedAtMillis, nowMillis) || stalePolicy.isStale(latest, nowMillis)) {
            return result(AnalysisDataStatus.STALE, reason = "market data is stale")
        }

        val close = candles.last().close
        val atr = AverageTrueRange(14).calculate(candles)
        val macd = Macd().calculate(candles)
        val bands = BollingerBands(20).calculate(candles)
        val raw = listOf(
            "SMA_20" to SimpleMovingAverage(20).calculate(candles),
            "EMA_20" to ExponentialMovingAverage(20).calculate(candles),
            "EMA_50" to ExponentialMovingAverage(50).calculate(candles),
            "RSI_14" to RelativeStrengthIndex(14).calculate(candles),
            "ATR_14" to atr,
            "ATR_PERCENT" to atr?.let { it / close * 100.0 },
            "ADX_14" to AverageDirectionalIndex(14).calculate(candles),
            "CMF_20" to ChaikinMoneyFlow(20).calculate(candles),
            "VWAP" to VolumeWeightedAveragePrice().calculate(candles),
            "REALIZED_VOLATILITY_20" to RollingVolatility(20).calculate(candles),
            "MACD" to macd?.macd,
            "MACD_SIGNAL" to macd?.signal,
            "MACD_HISTOGRAM" to macd?.histogram,
            "BB_LOWER_20" to bands?.lower,
            "BB_MIDDLE_20" to bands?.middle,
            "BB_UPPER_20" to bands?.upper
        )
        val values = raw.map { (name, value) ->
            IndicatorValue(name, value?.takeIf { it.isFinite() }, nowMillis, candles.size,
                value != null && value.isFinite())
        }
        val regime = regimeClassifier.classify(candles, receivedAtMillis, nowMillis, stalePolicy)
        val confluence = confluenceEngine.evaluate(StrategyContext(symbol, candles, nowMillis))
        val ready = values.any { it.valid } &&
            regime.regime != com.aitradx.quant.MarketRegime.UNCLASSIFIED
        val reasons = buildList {
            if (!ready) add("insufficient closed-candle history for full regime classification")
            addAll(regime.reasons)
            addAll(confluence.blockedReasons)
        }.distinct()
        return MarketIntelligenceSnapshot(
            symbol, interval, latest, receivedAtMillis, candles.size,
            if (ready) AnalysisDataStatus.READY else AnalysisDataStatus.INSUFFICIENT_HISTORY,
            values, macd?.macd, macd?.signal, macd?.histogram,
            bands?.lower, bands?.middle, bands?.upper,
            regime, confluence, reasons
        )
    }

    private fun blocked(symbol: String, reason: String) = ConfluenceResult(
        symbol, Direction.NEUTRAL, 0.0,
        MarketRegime.INSUFFICIENT_DATA, emptyList(), listOf(reason)
    )
}
