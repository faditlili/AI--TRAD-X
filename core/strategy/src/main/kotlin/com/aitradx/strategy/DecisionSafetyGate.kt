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

        // Revalidate the evidence at the final boundary. Do not trust a direction/score field
        // alone: a forged, empty, duplicated, malformed, or cross-symbol vote set must fail closed.
        val votes = confluence.votes
        val structurallyValidVotes = votes.all {
            it.strategyId.isNotBlank() &&
                it.symbol == confluence.symbol &&
                it.confidence.isFinite() &&
                it.confidence in 0.0..1.0
        }
        val strategyIds = votes.map { it.strategyId }
        val hasUniqueStrategyIds = strategyIds.distinct().size == votes.size
        val directionalAgreement = votes.count {
            it.direction == confluence.direction && it.direction != Direction.NEUTRAL
        }
        val requiredAgreement = confluence.requiredAgreement
        val requiredScore = confluence.requiredDirectionalScore
        val validRequirements = requiredAgreement >= 1 &&
            requiredScore.isFinite() && requiredScore in 0.0..1.0
        val weights = if (confluence.voteWeights.isEmpty()) {
            strategyIds.associateWith { 1.0 }
        } else {
            confluence.voteWeights
        }
        val validWeights = weights.keys == strategyIds.toSet() &&
            weights.values.all { it.isFinite() && it > 0.0 }
        val totalWeight = weights.values.sum()
        val expectedDirectionalScore = if (validWeights && totalWeight.isFinite() && totalWeight > 0.0) {
            votes.sumOf { vote ->
                if (vote.direction == confluence.direction) {
                    (weights[vote.strategyId] ?: 0.0) * vote.confidence
                } else 0.0
            } / totalWeight
        } else Double.NaN
        val validScore = confluence.agreementScore.isFinite() &&
            confluence.agreementScore in 0.0..1.0 &&
            confluence.agreementScore >= requiredScore &&
            expectedDirectionalScore.isFinite() &&
            kotlin.math.abs(confluence.agreementScore - expectedDirectionalScore) <= SCORE_EPSILON
        if (!structurallyValidVotes || !hasUniqueStrategyIds || !validRequirements ||
            !validWeights || directionalAgreement < requiredAgreement || !validScore) {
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

    private companion object {
        const val SCORE_EPSILON = 1e-9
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
