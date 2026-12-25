package com.aitradx.quant
import com.aitradx.market.Candle
data class KeltnerValue(val lower:Double,val middle:Double,val upper:Double)
class KeltnerChannel(private val emaPeriod:Int,private val atrPeriod:Int,private val multiplier:Double=2.0) {
 init { require(emaPeriod>0 && atrPeriod>0 && multiplier>0 && multiplier.isFinite()) }
 fun calculate(candles:List<Candle>):KeltnerValue? {
  val middle=ExponentialMovingAverage(emaPeriod).calculate(candles) ?: return null
  val atr=AverageTrueRange(atrPeriod).calculate(candles) ?: return null
  return KeltnerValue(middle-multiplier*atr,middle,middle+multiplier*atr)
 }
}
