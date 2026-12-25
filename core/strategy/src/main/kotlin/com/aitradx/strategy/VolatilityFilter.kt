package com.aitradx.strategy
import com.aitradx.quant.RollingVolatility
class VolatilityFilter(private val period:Int,private val maximum:Double) {
 init { require(period>1 && maximum.isFinite() && maximum>=0) }
 fun allows(context:StrategyContext):Boolean {
  val volatility=RollingVolatility(period).calculate(context.candles) ?: return false
  return volatility<=maximum
 }
}
