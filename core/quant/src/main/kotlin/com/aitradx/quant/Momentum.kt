package com.aitradx.quant
import com.aitradx.market.Candle
class Momentum(private val period:Int):Indicator {
 init { require(period>0) }
 override fun calculate(candles:List<Candle>):Double? {
  val c=candles.filter{it.isClosed}.map{it.close}
  if(c.size<=period) return null
  return c.last()-c[c.size-period-1]
 }
}
