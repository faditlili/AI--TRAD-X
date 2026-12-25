package com.aitradx.risk
data class RiskSnapshot(val equity:Double,val openRiskPct:Double,val dailyLossPct:Double,val capturedAt:Long) {
 init { require(equity.isFinite() && equity>0 && openRiskPct.isFinite() && openRiskPct>=0 && dailyLossPct.isFinite() && dailyLossPct>=0 && capturedAt>=0) }
}
