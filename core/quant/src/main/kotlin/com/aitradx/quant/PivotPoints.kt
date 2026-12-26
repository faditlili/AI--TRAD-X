package com.aitradx.quant
import com.aitradx.market.Candle
import com.aitradx.market.CandleSeriesValidator
data class PivotLevels(val pivot:Double,val resistance1:Double,val support1:Double,val resistance2:Double,val support2:Double)
object PivotPoints {
 fun calculate(previous:Candle):PivotLevels {
  require(CandleSeriesValidator.validateClosedSeries(listOf(previous))==null) {
   "pivot calculation requires one valid closed candle"
  }
  val p=(previous.high+previous.low+previous.close)/3.0
  return PivotLevels(p,2*p-previous.low,2*p-previous.high,p+(previous.high-previous.low),p-(previous.high-previous.low))
 }
}