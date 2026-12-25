package com.aitradx.quant
import com.aitradx.market.Candle
data class DonchianValue(val lower:Double,val middle:Double,val upper:Double)
class DonchianChannel(private val period:Int) {
 init { require(period>0) }
 fun calculate(candles:List<Candle>):DonchianValue? {
  val w=candles.filter{it.isClosed}.takeLast(period); if(w.size<period) return null
  val low=w.minOf{it.low}; val high=w.maxOf{it.high}
  return DonchianValue(low,(low+high)/2,high)
 }
}
