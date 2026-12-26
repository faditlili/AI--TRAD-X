package com.aitradx.trading

import java.math.BigDecimal
import java.math.RoundingMode

enum class ProtectionEventType { PARTIAL_TAKE_PROFIT, STOP_LOSS, BREAK_EVEN_STOP, TRAILING_STOP }
data class ProtectionEvent(
    val type: ProtectionEventType,
    val price: BigDecimal,
    val quantity: BigDecimal,
    val targetIndex: Int? = null
)

data class ProfitTarget(
    val price: BigDecimal,
    /** Percentage of the original position, not of the changing remainder. */
    val closePercent: BigDecimal
) {
    init {
        require(price > BigDecimal.ZERO)
        require(closePercent > BigDecimal.ZERO && closePercent <= BigDecimal("100"))
    }
}

data class TradeProtectionPlan(
    val position: ExactPosition,
    val initialStop: BigDecimal,
    val targets: List<ProfitTarget>,
    val breakEvenAtR: BigDecimal = BigDecimal("1"),
    val trailingAtrMultiple: BigDecimal? = null,
    val quantityStep: BigDecimal = BigDecimal("0.00000001"),
    val breakEvenStopPrice: BigDecimal? = null
) {
    init {
        require(initialStop > BigDecimal.ZERO)
        require(quantityStep > BigDecimal.ZERO)
        require(breakEvenAtR > BigDecimal.ZERO)
        require(trailingAtrMultiple == null || trailingAtrMultiple > BigDecimal.ZERO)
        require(targets.isNotEmpty())
        require(targets.fold(BigDecimal.ZERO) { total, target -> total.add(target.closePercent) } <= BigDecimal("100"))
        val isLong = position.side == PositionSide.LONG
        if (breakEvenStopPrice != null) {
            require(breakEvenStopPrice > BigDecimal.ZERO)
            require(if (isLong) breakEvenStopPrice >= position.entryPrice else breakEvenStopPrice <= position.entryPrice)
            require(if (isLong) breakEvenStopPrice < targets.first().price else breakEvenStopPrice > targets.first().price)
        }
        require(if (isLong) initialStop < position.entryPrice else initialStop > position.entryPrice) {
            "initial stop must be on the loss side of entry"
        }
        require(targets.zipWithNext().all { (a, b) ->
            if (isLong) a.price < b.price else a.price > b.price
        }) { "profit targets must be ordered away from entry" }
        require(targets.all { if (isLong) it.price > position.entryPrice else it.price < position.entryPrice }) {
            "profit targets must be beyond entry in the profitable direction"
        }
    }
}

data class TradeProtectionState(
    val plan: TradeProtectionPlan,
    val activeStop: BigDecimal = plan.initialStop,
    val remainingQuantity: BigDecimal = plan.position.quantity,
    val nextTargetIndex: Int = 0,
    val breakEvenActivated: Boolean = false,
    val closed: Boolean = false,
    val bestPriceSinceEntry: BigDecimal = plan.position.entryPrice
) {
    init {
        require(activeStop > BigDecimal.ZERO)
        require(remainingQuantity >= BigDecimal.ZERO && remainingQuantity <= plan.position.quantity)
        require(nextTargetIndex in 0..plan.targets.size)
        require(bestPriceSinceEntry > BigDecimal.ZERO)
        require(if (plan.position.side == PositionSide.LONG) bestPriceSinceEntry >= plan.position.entryPrice
            else bestPriceSinceEntry <= plan.position.entryPrice)
        require(!closed || remainingQuantity.compareTo(BigDecimal.ZERO) == 0)
    }
}

data class ProtectionUpdate(
    val state: TradeProtectionState,
    val events: List<ProtectionEvent>
)

/**
 * Deterministic, decimal-only position protection.
 * On a candle touching both stop and target, stop wins (conservative OHLC assumption).
 * Trailing stops are calculated from the completed candle close and become active
 * on the next candle; this avoids look-ahead/intrabar ordering assumptions.
 */
object TradeProtectionEngine {
    fun update(
        state: TradeProtectionState,
        high: BigDecimal,
        low: BigDecimal,
        close: BigDecimal,
        atr: BigDecimal? = null,
        open: BigDecimal? = null
    ): ProtectionUpdate {
        require(high > BigDecimal.ZERO && low > BigDecimal.ZERO && close > BigDecimal.ZERO)
        require(high >= low && close >= low && close <= high)
        require(atr == null || atr > BigDecimal.ZERO)
        require(open == null || (open > BigDecimal.ZERO && open >= low && open <= high))
        if (state.closed) return ProtectionUpdate(state, emptyList())

        val long = state.plan.position.side == PositionSide.LONG
        val stopTouched = if (long) low <= state.activeStop else high >= state.activeStop
        if (stopTouched) {
            val eventType = when {
                state.activeStop == (state.plan.breakEvenStopPrice ?: state.plan.position.entryPrice) -> ProtectionEventType.BREAK_EVEN_STOP
                state.activeStop != state.plan.initialStop -> ProtectionEventType.TRAILING_STOP
                else -> ProtectionEventType.STOP_LOSS
            }
            val stopFill = when {
                open == null -> state.activeStop
                long && open < state.activeStop -> open
                !long && open > state.activeStop -> open
                else -> state.activeStop
            }
            val event = ProtectionEvent(eventType, stopFill, state.remainingQuantity)
            return ProtectionUpdate(state.copy(remainingQuantity = BigDecimal.ZERO, closed = true), listOf(event))
        }

        var next = state
        val events = mutableListOf<ProtectionEvent>()
        while (next.nextTargetIndex < next.plan.targets.size) {
            val index = next.nextTargetIndex
            val target = next.plan.targets[index]
            val touched = if (long) high >= target.price else low <= target.price
            if (!touched) break

            val requested = next.plan.position.quantity
                .multiply(target.closePercent)
                .divide(BigDecimal("100"), 34, RoundingMode.DOWN)
            val closeQuantity = minOf(next.remainingQuantity, floorToStep(requested, next.plan.quantityStep))
            if (closeQuantity > BigDecimal.ZERO) {
                events += ProtectionEvent(ProtectionEventType.PARTIAL_TAKE_PROFIT, target.price, closeQuantity, index)
            }
            val remaining = next.remainingQuantity.subtract(closeQuantity)
            next = next.copy(
                remainingQuantity = remaining,
                nextTargetIndex = index + 1,
                closed = remaining.compareTo(BigDecimal.ZERO) == 0
            )
            if (next.closed) return ProtectionUpdate(next, events)
        }

        val initialRisk = if (long) next.plan.position.entryPrice.subtract(next.plan.initialStop)
            else next.plan.initialStop.subtract(next.plan.position.entryPrice)
        val favorableMove = if (long) high.subtract(next.plan.position.entryPrice)
            else next.plan.position.entryPrice.subtract(low)
        val breakEvenReached = favorableMove >= initialRisk.multiply(next.plan.breakEvenAtR)
        if (!next.breakEvenActivated && breakEvenReached) {
            val improved = tighten(next.activeStop, next.plan.breakEvenStopPrice ?: next.plan.position.entryPrice, long)
            if (improved != next.activeStop) {
                next = next.copy(activeStop = improved, breakEvenActivated = true)
                events += ProtectionEvent(ProtectionEventType.BREAK_EVEN_STOP, improved, next.remainingQuantity)
            }
        }

        val bestExtreme = if (long) maxOf(next.bestPriceSinceEntry, high) else minOf(next.bestPriceSinceEntry, low)
        next = next.copy(bestPriceSinceEntry = bestExtreme)
        val multiple = next.plan.trailingAtrMultiple
        if (multiple != null && atr != null && next.remainingQuantity > BigDecimal.ZERO) {
            val candidate = if (long) bestExtreme.subtract(atr.multiply(multiple))
                else bestExtreme.add(atr.multiply(multiple))
            val improved = tighten(next.activeStop, candidate, long)
            if (improved != next.activeStop) {
                next = next.copy(activeStop = improved)
                events += ProtectionEvent(ProtectionEventType.TRAILING_STOP, improved, next.remainingQuantity)
            }
        }
        return ProtectionUpdate(next, events)
    }

    private fun tighten(current: BigDecimal, candidate: BigDecimal, isLong: Boolean): BigDecimal =
        if (isLong) maxOf(current, candidate) else minOf(current, candidate)

    private fun floorToStep(quantity: BigDecimal, step: BigDecimal): BigDecimal =
        quantity.divide(step, 0, RoundingMode.DOWN).multiply(step)
}
