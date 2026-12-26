package com.aitradx.quant
import com.aitradx.market.Candle
class Momentum(private val period:Int):Indicator {
 init { require(period>0) }
 override fun calculate(candles:List<Candle>):Double? {
  val c=IndicatorSeries.closed(candles)?.map{it.close} ?: return null
  if(c.size<=period) return null
  return (c.last()-c[c.size-period-1]).takeIf{it.isFinite()}
 }
}