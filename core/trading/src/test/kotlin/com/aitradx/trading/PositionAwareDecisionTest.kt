package com.aitradx.trading

import com.aitradx.strategy.Direction
import com.aitradx.strategy.StrategyEvaluation
import kotlin.test.Test
import kotlin.test.assertEquals

class PositionAwareDecisionTest {
    private fun eval(direction: Direction) = StrategyEvaluation("test", "BTCUSDT", direction, 0.9, emptyList())

    @Test fun spotShortSignalClosesLongButDoesNotOpenShort() {
        val engine = PositionAwareDecisionEngine()
        assertEquals(PositionAction.SELL_TO_CLOSE, engine.decide(eval(Direction.SHORT_BIAS), PositionSide.LONG, true).action)
        assertEquals(PositionAction.HOLD, engine.decide(eval(Direction.SHORT_BIAS), null, true).action)
    }

    @Test fun oppositeSignalCoversShort() {
        assertEquals(PositionAction.BUY_TO_COVER,
            PositionAwareDecisionEngine(true).decide(eval(Direction.LONG_BIAS), PositionSide.SHORT, true).action)
    }

    @Test fun flatLongSignalOpensBuy() {
        assertEquals(PositionAction.BUY_TO_OPEN,
            PositionAwareDecisionEngine().decide(eval(Direction.LONG_BIAS), null, true).action)
    }
}
