package com.aitradx.trading
object ExposureCalculator {
 fun notional(positions:List<Position>,markPrices:Map<String,Double>):Double {
  return positions.sumOf { p ->
   val price=markPrices[p.symbol] ?: error("missing mark price for ${p.symbol}")
   require(price.isFinite() && price>0)
   p.quantity*price
  }
 }
}
