package com.aitradx.quant
import com.aitradx.market.Candle
data class StochasticValue(val percentK:Double,val percentD:Double)
class StochasticOscillator(private val period:Int=14,private val smooth:Int=3) {
 init { require(period>0 && smooth>0) }
 fun calculate(candles:List<Candle>):StochasticValue? {
  val closed=IndicatorSeries.closed(candles) ?: return null
  if(closed.size<period+smooth-1) return null
  val values=closed.windowed(period).map { w ->
   val low=w.minOf{it.low}; val high=w.maxOf{it.high}; val close=w.last().close
   if(high==low) 50.0 else (close-low)/(high-low)*100.0
  }
  val k=values.last(); val d=values.takeLast(smooth).average()
  if(!k.isFinite() || !d.isFinite()) return null
  return StochasticValue(k,d)
 }
}