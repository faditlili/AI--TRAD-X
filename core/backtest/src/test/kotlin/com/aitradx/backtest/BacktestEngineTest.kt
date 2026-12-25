package com.aitradx.backtest
import com.aitradx.market.Candle
import com.aitradx.strategy.MovingAverageCross
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertEquals
class BacktestEngineTest {
 private fun c(t:Long)=Candle("X","1m",t,t+1,10.0,11.0,9.0,10.0,1.0,true,"test")
 @Test fun rejectsOutOfOrderData(){ assertFailsWith<IllegalArgumentException>{BacktestEngine().replay(listOf(c(2),c(1)),MovingAverageCross(1,2))} }
 @Test fun replaysOnlyAfterFirstObservation(){ assertEquals(1,BacktestEngine().replay(listOf(c(1),c(2)),MovingAverageCross(1,2)).steps.size) }
}
