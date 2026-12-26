package com.aitradx.quant
import com.aitradx.market.Candle
class RateOfChange(private val period:Int):Indicator {
 init { require(period>0) }
 override fun calculate(candles:List<Candle>):Double? {
  val c=IndicatorSeries.closed(candles)?.map{it.close} ?: return null
  if(c.size<=period) return null
  val base=c[c.size-period-1]
  if(base<=0.0) return null
  return ((c.last()-base)/base*100.0).takeIf{it.isFinite()}
 }
}