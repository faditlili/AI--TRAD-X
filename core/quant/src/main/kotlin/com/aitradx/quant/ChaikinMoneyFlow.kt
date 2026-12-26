package com.aitradx.quant
import com.aitradx.market.Candle
class ChaikinMoneyFlow(private val period:Int):Indicator {
 init { require(period>0) }
 override fun calculate(candles:List<Candle>):Double? {
  val w=IndicatorSeries.closed(candles)?.takeLast(period) ?: return null
  if(w.size<period) return null
  val volume=w.sumOf{it.volume}; if(volume<=0.0) return null
  val flow=w.sumOf { c ->
   val multiplier=if(c.high==c.low) 0.0 else ((c.close-c.low)-(c.high-c.close))/(c.high-c.low)
   multiplier*c.volume
  }
  return (flow/volume).takeIf{it.isFinite()}
 }
}