package com.aitradx.strategy

import com.aitradx.market.MarketQualityDecision
import com.aitradx.market.MarketQualityGate
import com.aitradx.market.MarketQualityPolicy
import com.aitradx.market.OrderBookSnapshot
import com.aitradx.risk.ExactRiskDecision
import com.aitradx.risk.ExactRiskGate
import com.aitradx.risk.ExactRiskRequest

/**
 * Final deterministic safety boundary between advisory strategy consensus and paper execution.
 *
 * A positive strategy consensus is never sufficient on its own: the order book must be
 * fresh/tradable and the exact-decimal risk gate must approve the proposed loss. This class
 * only returns an approval decision; it does not create or submit an order.
 */
class DecisionSafetyGate(
    private val riskGate: ExactRiskGate,
    private val marketQualityPolicy: MarketQualityPolicy = MarketQualityPolicy()
) {
    fun evaluate(
        confluence: ConfluenceResult,
        orderBook: OrderBookSnapshot,
        riskRequest: ExactRiskRequest,
        nowMillis: Long
    ): DecisionSafetyResult {
        require(nowMillis >= 0) { "decision timestamp must be non-negative" }
        val reasons = mutableListOf<String>()
        if (orderBook.symbol.value != confluence.symbol) {
            return DecisionSafetyResult(
                approved = false,
                direction = null,
                marketQuality = null,
                risk = null,
                reasons = listOf("market symbol does not match strategy symbol")
            )
        }

        val quality = MarketQualityGate.evaluate(orderBook, nowMillis, marketQualityPolicy)
        if (!quality.tradable) {
            reasons.addAll(quality.reasons)
            return DecisionSafetyResult(false, null, quality, null, reasons.distinct())
        }

        if (confluence.direction == Direction.NEUTRAL || confluence.blockedReasons.isNotEmpty()) {
            if (confluence.blockedReasons.isEmpty()) {
                reasons.add("strategy consensus is neutral")
            } else {
                reasons.addAll(confluence.blockedReasons)
            }
            return DecisionSafetyResult(false, null, quality, null, reasons.distinct())
        }

        val risk = riskGate.evaluate(riskRequest)
        if (!risk.allowed) reasons.addAll(risk.reasons)
        return DecisionSafetyResult(
            approved = risk.allowed,
            direction = if (risk.allowed) confluence.direction else null,
            marketQuality = quality,
            risk = risk,
            reasons = reasons.distinct()
        )
    }
}

data class DecisionSafetyResult(
    val approved: Boolean,
    val direction: Direction?,
    val marketQuality: MarketQualityDecision?,
    val risk: ExactRiskDecision?,
    val reasons: List<String>
) {
    init {
        require(approved == (direction != null))
        require(!approved || (marketQuality?.tradable == true && risk?.allowed == true))
        require(approved || reasons.isNotEmpty())
    }
}
