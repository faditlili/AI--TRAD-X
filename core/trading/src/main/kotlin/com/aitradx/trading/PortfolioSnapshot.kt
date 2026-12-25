package com.aitradx.trading
data class PortfolioSnapshot(val capturedAt:Long,val cash:Double,val equity:Double,val openPositions:List<Position>,val realizedPnl:Double,val unrealizedPnl:Double) {
 init { require(capturedAt>=0 && cash.isFinite() && equity.isFinite() && realizedPnl.isFinite() && unrealizedPnl.isFinite()) }
}
