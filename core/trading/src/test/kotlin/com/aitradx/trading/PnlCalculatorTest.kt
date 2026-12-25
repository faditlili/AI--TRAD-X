package com.aitradx.trading
import kotlin.test.Test
import kotlin.test.assertEquals
class PnlCalculatorTest {
 private fun position(side:PositionSide)=Position("p","BTCUSDT",side,2.0,100.0,1)
 @Test fun calculatesLongProfit(){ assertEquals(20.0,PnlCalculator.gross(position(PositionSide.LONG),110.0)) }
 @Test fun calculatesShortProfit(){ assertEquals(20.0,PnlCalculator.gross(position(PositionSide.SHORT),90.0)) }
}
