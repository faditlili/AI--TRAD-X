package com.aitradx.backtest
data class EquityPoint(val timestamp:Long,val equity:Double)
data class EquityCurve(val points:List<EquityPoint>) {
 init { require(points.zipWithNext().all{(a,b)->b.timestamp>=a.timestamp}) }
}
