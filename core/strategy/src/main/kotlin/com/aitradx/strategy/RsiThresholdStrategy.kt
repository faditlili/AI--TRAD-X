package com.aitradx.strategy
import com.aitradx.quant.RelativeStrengthIndex
class RsiThresholdStrategy(private val period:Int=14,private val oversold:Double=30.0,private val overbought:Double=70.0):Strategy {
 init { require(oversold in 0.0..100.0 && overbought in 0.0..100.0 && oversold<overbought) }
 override fun evaluate(context:StrategyContext):StrategyEvaluation {
  val rsi=RelativeStrengthIndex(period).calculate(context.candles)
  val direction=when { rsi==null->Direction.NEUTRAL; rsi<=oversold->Direction.LONG_BIAS; rsi>=overbought->Direction.SHORT_BIAS; else->Direction.NEUTRAL }
  return StrategyEvaluation("rsi-threshold",context.symbol,direction,if(rsi==null || direction==Direction.NEUTRAL) 0.0 else 0.6,listOf("RSI threshold evaluation"))
 }
}
