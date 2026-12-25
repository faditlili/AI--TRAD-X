package com.aitradx.backtest
object PerformanceMetrics {
 fun winRatePct(trades:List<BacktestTrade>):Double=if(trades.isEmpty()) 0.0 else trades.count{it.netPnl>0}.toDouble()/trades.size*100.0
 fun profitFactor(trades:List<BacktestTrade>):Double {
  val gains=trades.filter{it.netPnl>0}.sumOf{it.netPnl}
  val losses=-trades.filter{it.netPnl<0}.sumOf{it.netPnl}
  return when { losses>0 -> gains/losses; gains>0 -> Double.POSITIVE_INFINITY; else -> 0.0 }
 }
}
