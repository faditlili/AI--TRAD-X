package com.aitradx.strategy
import com.aitradx.market.Candle
import kotlin.test.Test
import kotlin.test.assertEquals
class MovingAverageCrossTest {
 private fun c(i:Int,p:Double)=Candle("X","1m",i.toLong(),i+1L,p,p,p,p,1.0,true,"test")
 @Test fun insufficientHistoryIsNeutral(){
  val result=MovingAverageCross(2,3).evaluate(StrategyContext("X",listOf(c(1,1.0),c(2,2.0)),3))
  assertEquals(Direction.NEUTRAL,result.direction)
 }
}
