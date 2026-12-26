package com.aitradx.quant
import com.aitradx.market.Candle
class VolumeWeightedAveragePrice:Indicator {
 override fun calculate(candles:List<Candle>):Double? {
  val closed=IndicatorSeries.closed(candles) ?: return null
  val volume=closed.sumOf{it.volume}; if(volume<=0.0) return null
  return (closed.sumOf{((it.high+it.low+it.close)/3.0)*it.volume}/volume).takeIf{it.isFinite()}
 }
}