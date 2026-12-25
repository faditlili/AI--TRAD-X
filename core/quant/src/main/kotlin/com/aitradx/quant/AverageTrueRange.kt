package com.aitradx.quant
import com.aitradx.market.Candle
class AverageTrueRange(private val period:Int):Indicator {
 init { require(period>0) }
 override fun calculate(candles:List<Candle>):Double? {
  val closed=candles.filter{it.isClosed}
  if(closed.size<period+1) return null
  val ranges=closed.zipWithNext{previous,current ->
   maxOf(current.high-current.low,kotlin.math.abs(current.high-previous.close),kotlin.math.abs(current.low-previous.close))
  }
  return ranges.takeLast(period).average()
 }
}
