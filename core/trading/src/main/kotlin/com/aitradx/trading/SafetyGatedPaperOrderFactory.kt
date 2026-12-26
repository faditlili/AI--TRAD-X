package com.aitradx.trading

import com.aitradx.market.OrderBookSnapshot
import com.aitradx.risk.ExactRiskRequest
import com.aitradx.strategy.DecisionSafetyGate
import com.aitradx.strategy.Direction
import com.aitradx.strategy.MarketIntelligenceSnapshot
import java.math.BigDecimal

/**
 * The supported conversion from market intelligence to a paper order.
 *
 * Re-runs the advisory and final safety checks immediately before constructing
 * an order. Quantity is derived from exact risk sizing (never caller supplied),
 * and its estimated cash risk must fit within the final gate's proposed-loss
 * budget. This factory does not persist or execute orders.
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
        if (orderId.isBlank() || limitPrice?.let { it <= BigDecimal.ZERO } == true ||
            sizingRequest.equity.compareTo(riskRequest.equity) != 0
        ) return null

        val sizing = ExactRiskSizing.calculate(sizingRequest) ?: return null
        if (sizing.estimatedCashRisk > riskRequest.proposedLoss) return null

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
