package com.aitradx.strategy
class BreakoutStrategy(private val lookback:Int):Strategy {
 init { require(lookback>=2) }
 override fun evaluate(context:StrategyContext):StrategyEvaluation {
  val candles=context.candles.filter{it.isClosed}
  if(candles.size<=lookback) return StrategyEvaluation("range-breakout",context.symbol,Direction.NEUTRAL,0.0,listOf("insufficient history"))
  val previous=candles.dropLast(1).takeLast(lookback)
  val last=candles.last()
  val direction=when { last.close>previous.maxOf{it.high}->Direction.LONG_BIAS; last.close<previous.minOf{it.low}->Direction.SHORT_BIAS; else->Direction.NEUTRAL }
  return StrategyEvaluation("range-breakout",context.symbol,direction,if(direction==Direction.NEUTRAL) 0.0 else 0.7,listOf("closed-candle range breakout"))
 }
}
