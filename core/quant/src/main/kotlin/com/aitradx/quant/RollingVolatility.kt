package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.math.sqrt
class RollingVolatility(private val period:Int):Indicator {
 init { require(period>1) }
 override fun calculate(candles:List<Candle>):Double? {
  val prices=IndicatorSeries.closed(candles)?.map{it.close} ?: return null
  if(prices.size<period+1) return null
  val returns=prices.takeLast(period+1).zipWithNext{a,b->(b-a)/a}
  val mean=returns.average()
  val variance=returns.sumOf{(it-mean)*(it-mean)}/(returns.size-1)
  return sqrt(variance).takeIf{it.isFinite()}
 }
}