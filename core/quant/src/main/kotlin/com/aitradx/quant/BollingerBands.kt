package com.aitradx.quant
import com.aitradx.market.Candle
import kotlin.math.sqrt
data class BandValues(val lower:Double,val middle:Double,val upper:Double)
class BollingerBands(private val period:Int,private val deviations:Double=2.0) {
 init { require(period>1); require(deviations.isFinite() && deviations>0) }
 fun calculate(candles:List<Candle>):BandValues? {
  val values=IndicatorSeries.closed(candles)?.takeLast(period)?.map{it.close} ?: return null
  if(values.size<period) return null
  val mean=values.average()
  val variance=values.sumOf{(it-mean)*(it-mean)}/period
  val width=sqrt(variance)*deviations
  return BandValues(mean-width,mean,mean+width)
 }
}