package com.aitradx.risk
data class RiskLimit(val name:String,val maximumPct:Double) {
 init { require(name.isNotBlank() && maximumPct.isFinite() && maximumPct in 0.0..100.0) }
}
