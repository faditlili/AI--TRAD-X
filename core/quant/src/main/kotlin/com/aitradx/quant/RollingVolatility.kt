package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.math.sqrt
class RollingVolatility(private val period:Int):Indicator {
 init { require(period>1) }
 override fun calculate(candles:List<Candle>):Double? {
  val prices=candles.filter{it.isClosed}.map{it.close}
  if(prices.size<period+1) return null
  val returns=prices.takeLast(period+1).zipWithNext{a,b->(b-a)/a}
  val mean=returns.average()
  return sqrt(returns.sumOf{(it-mean)*(it-mean)}/(returns.size-1))
 }
}
