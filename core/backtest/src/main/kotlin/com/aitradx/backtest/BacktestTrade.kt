package com.aitradx.backtest
data class BacktestTrade(val entryTime:Long,val exitTime:Long,val entryPrice:Double,val exitPrice:Double,val quantity:Double,val netPnl:Double)
