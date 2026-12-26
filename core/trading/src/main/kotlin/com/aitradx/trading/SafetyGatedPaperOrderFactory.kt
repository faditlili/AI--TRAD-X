package com.aitradx.trading

import com.aitradx.market.OrderBookSnapshot
import com.aitradx.risk.ExactRiskRequest
import com.aitradx.strategy.DecisionSafetyGate
import com.aitradx.strategy.Direction
import com.aitradx.strategy.MarketIntelligenceSnapshot
import java.math.BigDecimal

/**
 * Converts an already-approved market decision into a paper order.
 * Sizing is tied to the executable side of the supplied book (or a safer
 * resting limit), and the stop must be on the loss side of that entry.
 * This factory never persists or executes orders.
 */
class SafetyGatedPaperOrderFactory(
    private val decisionEngine: TradeSignalDecisionEngine = TradeSignalDecisionEngine()
) {
    fun create(
        snapshot: MarketIntelligenceSnapshot,
        safetyGate: DecisionSafetyGate,
        orderBook: OrderBookSnapshot,
        riskRequest: ExactRiskRequest,
        sizingRequest: ExactSizingRequest,
        nowMillis: Long,
        limitPrice: BigDecimal? = null,
        orderId: String
    ): PaperOrder? {
        if (orderId.isBlank() || nowMillis < 0L ||
            limitPrice?.let { it <= BigDecimal.ZERO } == true ||
            sizingRequest.equity.compareTo(riskRequest.equity) != 0 ||
            riskRequest.proposedLoss <= BigDecimal.ZERO ||
            orderBook.bids.isEmpty() || orderBook.asks.isEmpty()
        ) return null

        val decision = decisionEngine.decide(
            snapshot = snapshot,
            safetyGate = safetyGate,
            orderBook = orderBook,
            riskRequest = riskRequest,
            nowMillis = nowMillis
        )
        val side = when (decision.action) {
            TradeAction.BUY -> {
                if (snapshot.confluence.direction != Direction.LONG_BIAS) return null
                OrderSide.BUY
            }
            TradeAction.SELL -> {
                if (snapshot.confluence.direction != Direction.SHORT_BIAS) return null
                OrderSide.SELL
            }
            TradeAction.HOLD -> return null
        }
        if (decision.symbol != snapshot.symbol || orderBook.symbol.value != snapshot.symbol) return null

        val bestBid = BigDecimal.valueOf(orderBook.bids.first().price)
        val bestAsk = BigDecimal.valueOf(orderBook.asks.first().price)
        val executableReference = if (side == OrderSide.BUY) bestAsk else bestBid
        val sizingEntry = sizingRequest.entry
        if (limitPrice == null) {
            if (sizingEntry.compareTo(executableReference) != 0) return null
        } else {
            if (sizingEntry.compareTo(limitPrice) != 0) return null
            // A buy limit cannot fill above its limit; a sell limit cannot fill below it.
            if (side == OrderSide.BUY && limitPrice > bestAsk) return null
            if (side == OrderSide.SELL && limitPrice < bestBid) return null
        }

        if ((side == OrderSide.BUY && sizingRequest.stop >= sizingEntry) ||
            (side == OrderSide.SELL && sizingRequest.stop <= sizingEntry)
        ) return null

        val sizing = ExactRiskSizing.calculate(sizingRequest) ?: return null
        if (sizing.estimatedCashRisk > riskRequest.proposedLoss) return null

        val quantityAsDouble = sizing.quantity.toDouble()
        val limitAsDouble = limitPrice?.toDouble()
        if (!quantityAsDouble.isFinite() || quantityAsDouble <= 0.0 ||
            (limitPrice != null && (limitAsDouble == null || !limitAsDouble.isFinite() || limitAsDouble <= 0.0))
        ) return null

        return PaperOrder(
            id = orderId,
            symbol = snapshot.symbol,
            side = side,
            quantity = quantityAsDouble,
            limitPrice = limitAsDouble,
            createdAt = nowMillis
        )
    }
}
