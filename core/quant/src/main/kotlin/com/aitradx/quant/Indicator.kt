package com.aitradx.quant
import com.aitradx.market.Candle
fun interface Indicator { fun calculate(candles:List<Candle>):Double? }
class SimpleMovingAverage(private val period:Int):Indicator {
 init { require(period>0) }
 override fun calculate(candles:List<Candle>):Double? {
  if(candles.size<period) return null
  val window=candles.takeLast(period)
  if(window.any{!it.isClosed}) return null
  return window.map{it.close}.average()
 }
}
