package com.aitradx.backtest

import com.aitradx.market.Candle
import com.aitradx.market.CandleValidator
import com.aitradx.strategy.Direction
import com.aitradx.strategy.Strategy
import com.aitradx.strategy.StrategyContext

/**
 * Long-only spot simulation. Signals are evaluated after a candle closes and
 * orders are filled at the next candle open, preventing same-bar look-ahead.
 */
data class PortfolioSimulationConfig(
    val initialCapital: Double,
    val feeRate: Double,
    val slippageBps: Double,
    val maxAllocationPct: Double = 100.0
) {
    init {
        require(initialCapital.isFinite() && initialCapital > 0.0)
        require(feeRate.isFinite() && feeRate >= 0.0 && feeRate < 1.0)
        require(slippageBps.isFinite() && slippageBps >= 0.0 && slippageBps < 10_000.0)
        require(maxAllocationPct.isFinite() && maxAllocationPct > 0.0 && maxAllocationPct <= 100.0)
    }
}

data class SimulatedPortfolioTrade(
    val entryTime: Long,
    val exitTime: Long,
    val quantity: Double,
    val entryPrice: Double,
    val exitPrice: Double,
    val entryFee: Double,
    val exitFee: Double,
    val netPnl: Double
)

data class PortfolioSimulationResult(
    val symbol: String,
    val equityCurve: EquityCurve,
    val trades: List<SimulatedPortfolioTrade>,
    val feesPaid: Double,
    val finalEquity: Double,
    val totalReturnPct: Double,
    val maxDrawdownPct: Double,
    val winRatePct: Double,
    val openPositionQuantity: Double
)

private data class OpenSimulationPosition(
    val quantity: Double,
    val entryPrice: Double,
    val entryFee: Double,
    val entryNotional: Double,
    val entryTime: Long
)

class PortfolioSimulator {
    fun run(
        candles: List<Candle>,
        strategy: Strategy,
        config: PortfolioSimulationConfig
    ): PortfolioSimulationResult {
        require(candles.size >= 2) { "at least two candles are required for next-bar execution" }
        val symbol = candles.first().symbol
        val interval = candles.first().interval
        require(candles.all {
            it.symbol == symbol && it.interval == interval && it.isClosed &&
                CandleValidator.validate(it).isEmpty()
        }) { "simulation requires valid closed candles for one symbol and interval" }
        require(candles.zipWithNext().all { (a, b) ->
            b.openTime > a.openTime && b.openTime > a.closeTime
        }) { "candles must be strictly chronological and non-overlapping" }

        var cash = config.initialCapital
        var position: OpenSimulationPosition? = null
        var feesPaid = 0.0
        var pendingDirection = Direction.NEUTRAL
        val curve = mutableListOf<EquityPoint>()
        val trades = mutableListOf<SimulatedPortfolioTrade>()

        candles.forEachIndexed { index, candle ->
            // Execute only a signal produced by the previous, already-closed candle.
            if (index > 0) {
                when {
                    pendingDirection == Direction.LONG_BIAS && position == null -> {
                        val executionPrice = candle.open * (1.0 + config.slippageBps / 10_000.0)
                        val allocation = cash * (config.maxAllocationPct / 100.0)
                        var quantity = allocation / (executionPrice * (1.0 + config.feeRate))
                        if (quantity.isFinite() && quantity > 0.0) {
                            var notional = quantity * executionPrice
                            var fee = notional * config.feeRate
                            // Floating-point rounding can make an exactly affordable
                            // order exceed its cash budget by one ULP (e.g. 1000/110*110).
                            if (notional + fee > minOf(cash, allocation)) {
                                quantity = Math.nextDown(quantity)
                                notional = quantity * executionPrice
                                fee = notional * config.feeRate
                            }
                            if (notional.isFinite() && fee.isFinite() &&
                                notional > 0.0 && notional + fee <= minOf(cash, allocation)
                            ) {
                                cash -= notional + fee
                                feesPaid += fee
                                position = OpenSimulationPosition(
                                    quantity, executionPrice, fee, notional, candle.openTime
                                )
                            }
                        }
                    }
                    pendingDirection == Direction.SHORT_BIAS && position != null -> {
                        val open = position!!
                        val executionPrice = candle.open * (1.0 - config.slippageBps / 10_000.0)
                        val proceeds = open.quantity * executionPrice
                        val exitFee = proceeds * config.feeRate
                        require(proceeds.isFinite() && exitFee.isFinite()) {
                            "simulation exit notional or fee overflow"
                        }
                        cash += proceeds - exitFee
                        feesPaid += exitFee
                        trades += SimulatedPortfolioTrade(
                            open.entryTime, candle.openTime, open.quantity,
                            open.entryPrice, executionPrice, open.entryFee, exitFee,
                            (proceeds - exitFee) - (open.entryNotional + open.entryFee)
                        )
                        position = null
                    }
                }
            }

            val markedEquity = cash + (position?.quantity ?: 0.0) * candle.close
            require(markedEquity.isFinite() && markedEquity >= 0.0) {
                "simulation equity became invalid"
            }
            curve += EquityPoint(candle.closeTime, markedEquity)

            // Evaluation at this close can only be executed at the next candle open.
            val evaluation = strategy.evaluate(
                StrategyContext(symbol, candles.take(index + 1), candle.closeTime)
            )
            pendingDirection = evaluation.direction
        }

        val finalEquity = curve.last().equity
        val totalReturnPct = (finalEquity / config.initialCapital - 1.0) * 100.0
        val maxDrawdownPct = DrawdownCalculator.maxDrawdownPct(curve)
        val winRate = if (trades.isEmpty()) 0.0 else
            trades.count { it.netPnl > 0.0 }.toDouble() / trades.size * 100.0

        return PortfolioSimulationResult(
            symbol = symbol,
            equityCurve = EquityCurve(curve),
            trades = trades.toList(),
            feesPaid = feesPaid,
            finalEquity = finalEquity,
            totalReturnPct = totalReturnPct,
            maxDrawdownPct = maxDrawdownPct,
            winRatePct = winRate,
            openPositionQuantity = position?.quantity ?: 0.0
        )
    }
}
