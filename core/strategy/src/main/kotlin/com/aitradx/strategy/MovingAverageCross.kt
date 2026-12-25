package com.aitradx.strategy
class MovingAverageCross(private val fastPeriod:Int,private val slowPeriod:Int):Strategy {
 init { require(fastPeriod>0 && slowPeriod>fastPeriod) }
 override fun evaluate(context:StrategyContext):StrategyEvaluation {
  val closes=context.candles.filter{it.isClosed}.map{it.close}
  if(closes.size<slowPeriod+1) return StrategyEvaluation("ma-cross",context.symbol,Direction.NEUTRAL,0.0,listOf("insufficient closed candles"))
  val fastNow=closes.takeLast(fastPeriod).average()
  val slowNow=closes.takeLast(slowPeriod).average()
  val fastPrev=closes.dropLast(1).takeLast(fastPeriod).average()
  val slowPrev=closes.dropLast(1).takeLast(slowPeriod).average()
  val direction=when {
   fastPrev<=slowPrev && fastNow>slowNow -> Direction.LONG_BIAS
   fastPrev>=slowPrev && fastNow<slowNow -> Direction.SHORT_BIAS
   else -> Direction.NEUTRAL
  }
  return StrategyEvaluation("ma-cross",context.symbol,direction,if(direction==Direction.NEUTRAL) 0.0 else 0.65,listOf("closed-candle moving-average crossover"))
 }
}
