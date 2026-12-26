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
 * A positive strategy consensus is never sufficient on its own: its evidence must be present
 * and internally consistent, the order book must be fresh/tradable, and exact-decimal risk
 * checks must approve the proposed loss. This class never creates or submits an order.
 */
class DecisionSafetyGate(
    private val riskGate: ExactRiskGate,
    private val marketQualityPolicy: MarketQualityPolicy = MarketQualityPolicy(),
    private val minimumAgreement: Int = 2,
    private val minimumAgreementScore: Double = 0.65
) {
    init {
        require(minimumAgreement >= 1)
        require(minimumAgreementScore.isFinite() && minimumAgreementScore in 0.0..1.0)
    }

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

        // Revalidate the evidence at the final boundary. Do not trust a direction/score field
        // alone: a forged, empty, duplicated, malformed, or cross-symbol vote set must fail closed.
        val votes = confluence.votes
        val structurallyValidVotes = votes.all {
            it.strategyId.isNotBlank() &&
                it.symbol == confluence.symbol &&
                it.confidence.isFinite() &&
                it.confidence in 0.0..1.0
        }
        val hasUniqueStrategyIds = votes.map { it.strategyId }.distinct().size == votes.size
        val directionalAgreement = votes.count {
            it.direction == confluence.direction && it.direction != Direction.NEUTRAL
        }
        val validScore = confluence.agreementScore.isFinite() &&
            confluence.agreementScore in minimumAgreementScore..1.0
        if (!structurallyValidVotes || !hasUniqueStrategyIds ||
            directionalAgreement < minimumAgreement || !validScore) {
            return DecisionSafetyResult(
                approved = false,
                direction = null,
                marketQuality = quality,
                risk = null,
                reasons = listOf("strategy consensus evidence is insufficient or invalid")
            )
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
