package com.aitradx.backtest

import com.aitradx.market.Candle
import com.aitradx.market.CandleValidator
import com.aitradx.strategy.Direction
import com.aitradx.strategy.Strategy
import com.aitradx.strategy.StrategyContext
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Long-only spot simulation with decimal accounting.
 *
 * Market data enters this module as Double because that is the current Candle
 * contract. Values are converted through BigDecimal.valueOf (never the
 * BigDecimal(Double) constructor), then all notional, fee, cash, quantity and
 * PnL arithmetic is performed with BigDecimal. Quantity is rounded DOWN to
 * the configured base-asset precision so an order can never overspend cash.
 */
data class PortfolioSimulationConfig(
    val initialCapital: Double,
    val feeRate: Double,
    val slippageBps: Double,
    val maxAllocationPct: Double = 100.0,
    val quantityScale: Int = 8,
    val initialCapitalDecimal: String? = null,
    val feeRateDecimal: String? = null,
    val slippageBpsDecimal: String? = null,
    val maxAllocationPctDecimal: String? = null
) {
    init {
        require(initialCapital.isFinite() && initialCapital > 0.0)
        require(feeRate.isFinite() && feeRate >= 0.0 && feeRate < 1.0)
        require(slippageBps.isFinite() && slippageBps >= 0.0 && slippageBps < 10_000.0)
        require(maxAllocationPct.isFinite() && maxAllocationPct > 0.0 && maxAllocationPct <= 100.0)
        require(quantityScale in 0..18) { "quantityScale must be between 0 and 18" }
        initialCapitalDecimal?.let { require(runCatching { BigDecimal(it) }.getOrNull()?.let { n -> n > BigDecimal.ZERO } == true) }
        feeRateDecimal?.let { require(runCatching { BigDecimal(it) }.getOrNull()?.let { n -> n >= BigDecimal.ZERO && n < BigDecimal.ONE } == true) }
        slippageBpsDecimal?.let { require(runCatching { BigDecimal(it) }.getOrNull()?.let { n -> n >= BigDecimal.ZERO && n < BigDecimal("10000") } == true) }
        maxAllocationPctDecimal?.let { require(runCatching { BigDecimal(it) }.getOrNull()?.let { n -> n > BigDecimal.ZERO && n <= BigDecimal("100") } == true) }
    }
}

data class ExactSimulatedPortfolioTrade(
    val entryTime: Long,
    val exitTime: Long,
    val quantity: BigDecimal,
    val entryPrice: BigDecimal,
    val exitPrice: BigDecimal,
    val entryFee: BigDecimal,
    val exitFee: BigDecimal,
    val netPnl: BigDecimal
)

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
    val openPositionQuantity: Double,
    val exactTrades: List<ExactSimulatedPortfolioTrade>,
    val feesPaidExact: BigDecimal,
    val finalEquityExact: BigDecimal,
    val totalReturnPctExact: BigDecimal,
    val maxDrawdownPctExact: BigDecimal,
    val openPositionQuantityExact: BigDecimal,
    val openPositionEntryPriceExact: BigDecimal?
)

private data class OpenSimulationPosition(
    val quantity: BigDecimal,
    val entryPrice: BigDecimal,
    val entryFee: BigDecimal,
    val entryNotional: BigDecimal,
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

        val zero = BigDecimal.ZERO
        val hundred = BigDecimal("100")
        val feeRate = config.feeRateDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(config.feeRate)
        val slippageBps = config.slippageBpsDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(config.slippageBps)
        val allocationPct = config.maxAllocationPctDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(config.maxAllocationPct)
        val slippageRate = slippageBps.divide(BigDecimal("10000"))
        val allocationRate = allocationPct.divide(hundred)
        val initialCapital = config.initialCapitalDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(config.initialCapital)
        val quantityRounding = RoundingMode.DOWN

        var cash = initialCapital
        var position: OpenSimulationPosition? = null
        var feesPaid = zero
        var pendingDirection = Direction.NEUTRAL
        val curve = mutableListOf<EquityPoint>()
        val exactCurve = mutableListOf<ExactEquityPoint>()
        val exactTrades = mutableListOf<ExactSimulatedPortfolioTrade>()

        candles.forEachIndexed { index, candle ->
            if (index > 0) {
                when {
                    pendingDirection == Direction.LONG_BIAS && position == null -> {
                        val rawOpen = candle.openDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(candle.open)
                        val executionPrice = rawOpen.multiply(BigDecimal.ONE.add(slippageRate))
                        val allocation = cash.multiply(allocationRate)
                        val unitCostWithFee = executionPrice.multiply(BigDecimal.ONE.add(feeRate))
                        val quantity = allocation.divide(
                            unitCostWithFee, config.quantityScale, quantityRounding
                        )
                        if (quantity > zero) {
                            val notional = quantity.multiply(executionPrice)
                            val fee = notional.multiply(feeRate)
                            val totalCost = notional.add(fee)
                            check(totalCost <= cash && totalCost <= allocation) {
                                "decimal accounting invariant: entry exceeds cash allocation"
                            }
                            cash = cash.subtract(totalCost)
                            feesPaid = feesPaid.add(fee)
                            position = OpenSimulationPosition(
                                quantity, executionPrice, fee, notional, candle.openTime
                            )
                        }
                    }
                    pendingDirection == Direction.SHORT_BIAS && position != null -> {
                        val open = checkNotNull(position)
                        val rawOpen = candle.openDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(candle.open)
                        val executionPrice = rawOpen.multiply(BigDecimal.ONE.subtract(slippageRate))
                        val proceeds = open.quantity.multiply(executionPrice)
                        val exitFee = proceeds.multiply(feeRate)
                        check(proceeds >= zero && exitFee >= zero) {
                            "decimal accounting invariant: negative exit proceeds or fee"
                        }
                        cash = cash.add(proceeds.subtract(exitFee))
                        feesPaid = feesPaid.add(exitFee)
                        exactTrades += ExactSimulatedPortfolioTrade(
                            open.entryTime, candle.openTime, open.quantity,
                            open.entryPrice, executionPrice, open.entryFee, exitFee,
                            proceeds.subtract(exitFee).subtract(open.entryNotional.add(open.entryFee))
                        )
                        position = null
                    }
                }
            }

            val close = candle.closeDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(candle.close)
            val markedEquity = cash.add((position?.quantity ?: zero).multiply(close))
            check(markedEquity >= zero) { "decimal accounting invariant: negative equity" }
            val projectedEquity = markedEquity.toDouble()
            require(projectedEquity.isFinite()) { "equity exceeds supported chart numeric range" }
            curve += EquityPoint(candle.closeTime, projectedEquity)
            exactCurve += ExactEquityPoint(candle.closeTime, markedEquity)

            val evaluation = strategy.evaluate(
                StrategyContext(symbol, candles.take(index + 1), candle.closeTime)
            )
            pendingDirection = evaluation.direction
        }

        val finalEquity = cash.add((position?.quantity ?: zero)
            .multiply(candles.last().closeDecimal?.let(::BigDecimal) ?: BigDecimal.valueOf(candles.last().close)))
        val totalReturnPct = finalEquity.subtract(initialCapital)
            .multiply(hundred)
            .divide(initialCapital, 34, RoundingMode.HALF_EVEN)
        val maxDrawdownPct = ExactDrawdownCalculator.maxDrawdownPct(exactCurve)
        val finalOpenQuantity = position?.quantity ?: zero
        val projectedTrades = exactTrades.map {
            SimulatedPortfolioTrade(
                it.entryTime, it.exitTime, it.quantity.toDouble(),
                it.entryPrice.toDouble(), it.exitPrice.toDouble(),
                it.entryFee.toDouble(), it.exitFee.toDouble(), it.netPnl.toDouble()
            )
        }
        val winRate = if (exactTrades.isEmpty()) zero else
            BigDecimal.valueOf(exactTrades.count { it.netPnl > zero }.toLong())
                .multiply(hundred)
                .divide(BigDecimal.valueOf(exactTrades.size.toLong()), 12, RoundingMode.HALF_EVEN)

        return PortfolioSimulationResult(
            symbol = symbol,
            equityCurve = EquityCurve(curve),
            trades = projectedTrades,
            feesPaid = feesPaid.toDouble(),
            finalEquity = finalEquity.toDouble(),
            totalReturnPct = totalReturnPct.toDouble(),
            maxDrawdownPct = maxDrawdownPct.toDouble(),
            winRatePct = winRate.toDouble(),
            openPositionQuantity = finalOpenQuantity.toDouble(),
            exactTrades = exactTrades.toList(),
            feesPaidExact = feesPaid,
            finalEquityExact = finalEquity,
            totalReturnPctExact = totalReturnPct,
            maxDrawdownPctExact = maxDrawdownPct,
            openPositionQuantityExact = finalOpenQuantity,
            openPositionEntryPriceExact = position?.entryPrice
        )
    }
}

data class ExactEquityPoint(val timestamp: Long, val equity: BigDecimal)

object ExactDrawdownCalculator {
    fun maxDrawdownPct(points: List<ExactEquityPoint>): BigDecimal {
        if (points.isEmpty()) return BigDecimal.ZERO
        require(points.all { it.equity >= BigDecimal.ZERO }) { "equity cannot be negative" }
        var peak = points.first().equity
        var worst = BigDecimal.ZERO
        points.forEach { point ->
            if (point.equity > peak) peak = point.equity
            if (peak > BigDecimal.ZERO) {
                val drawdown = peak.subtract(point.equity)
                    .multiply(BigDecimal("100"))
                    .divide(peak, 34, RoundingMode.HALF_EVEN)
                if (drawdown > worst) worst = drawdown
            }
        }
        return worst
    }
}
