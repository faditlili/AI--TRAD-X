package com.aitradx.trading
object PositionSizer {
 fun quantity(equity:Double,riskPct:Double,entryPrice:Double,stopPrice:Double):Double? {
  if(!equity.isFinite() || equity<=0 || !riskPct.isFinite() || riskPct<=0 || riskPct>100) return null
  if(!entryPrice.isFinite() || entryPrice<=0 || !stopPrice.isFinite() || stopPrice<=0 || entryPrice==stopPrice) return null
  val riskCash=equity*riskPct/100.0
  val result=riskCash/kotlin.math.abs(entryPrice-stopPrice)
  return result.takeIf{it.isFinite() && it>0}
 }
}
