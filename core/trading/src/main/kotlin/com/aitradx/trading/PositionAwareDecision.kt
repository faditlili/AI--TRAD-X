package com.aitradx.trading

import com.aitradx.strategy.Direction
import com.aitradx.strategy.StrategyEvaluation

enum class PositionAction { BUY_TO_OPEN, SELL_TO_OPEN, SELL_TO_CLOSE, BUY_TO_COVER, HOLD }

data class PositionDecision(
    val action: PositionAction,
    val symbol: String,
    val reasons: List<String>
)

/**
 * Separates spot sell-to-close from opening a short.
 * Short opening is disabled by default and must be enabled explicitly for a
 * derivatives account with its own margin/liquidation controls.
 */
class PositionAwareDecisionEngine(private val allowShortOpening: Boolean = false) {
    fun decide(
        evaluation: StrategyEvaluation,
        currentPosition: PositionSide?,
        signalFresh: Boolean,
        confidenceFloor: Double = 0.70
    ): PositionDecision {
        fun hold(reason: String) = PositionDecision(PositionAction.HOLD, evaluation.symbol, evaluation.reasons + reason)
        if (evaluation.symbol.isBlank()) return hold("missing symbol")
        if (!signalFresh) return hold("stale signal")
        if (!evaluation.confidence.isFinite() || evaluation.confidence !in confidenceFloor..1.0) {
            return hold("confidence below threshold or invalid")
        }
        return when (evaluation.direction) {
            Direction.LONG_BIAS -> when (currentPosition) {
                null -> PositionDecision(PositionAction.BUY_TO_OPEN, evaluation.symbol, evaluation.reasons)
                PositionSide.SHORT -> PositionDecision(PositionAction.BUY_TO_COVER, evaluation.symbol, evaluation.reasons)
                PositionSide.LONG -> hold("long position already open")
            }
            Direction.SHORT_BIAS -> when (currentPosition) {
                PositionSide.LONG -> PositionDecision(PositionAction.SELL_TO_CLOSE, evaluation.symbol, evaluation.reasons)
                PositionSide.SHORT -> hold("short position already open")
                null -> if (allowShortOpening) {
                    PositionDecision(PositionAction.SELL_TO_OPEN, evaluation.symbol, evaluation.reasons)
                } else hold("short opening disabled; spot sell cannot create a short")
            }
            Direction.NEUTRAL -> hold("neutral signal")
        }
    }
}
