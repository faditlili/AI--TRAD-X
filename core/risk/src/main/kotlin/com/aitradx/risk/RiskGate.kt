package com.aitradx.risk
data class RiskPolicy(val enabled:Boolean=false,val maxRiskPerTradePct:Double=1.0,
 val maxPortfolioRiskPct:Double=5.0,val maxDailyLossPct:Double=3.0)
data class RiskRequest(val equity:Double,val proposedLoss:Double,val portfolioRiskPct:Double,val dailyLossPct:Double)
data class RiskDecision(val allowed:Boolean,val reasons:List<String>)
class RiskGate(private val policy:RiskPolicy) {
 fun evaluate(r:RiskRequest):RiskDecision {
  fun reject(s:String)=RiskDecision(false,listOf(s))
  if(!policy.enabled) return reject("trading disabled")
  if(!r.equity.isFinite() || r.equity<=0) return reject("invalid equity")
  if(!r.proposedLoss.isFinite() || r.proposedLoss<=0) return reject("invalid proposed loss")
  if(!r.portfolioRiskPct.isFinite() || r.portfolioRiskPct<0) return reject("invalid portfolio risk")
  if(!r.dailyLossPct.isFinite() || r.dailyLossPct<0) return reject("invalid daily loss")
  val tradePct=r.proposedLoss/r.equity*100.0
  if(tradePct>policy.maxRiskPerTradePct) return reject("per-trade limit exceeded")
  if(r.portfolioRiskPct+tradePct>policy.maxPortfolioRiskPct) return reject("portfolio limit exceeded")
  if(r.dailyLossPct>=policy.maxDailyLossPct) return reject("daily loss limit reached")
  return RiskDecision(true,emptyList())
 }
}
