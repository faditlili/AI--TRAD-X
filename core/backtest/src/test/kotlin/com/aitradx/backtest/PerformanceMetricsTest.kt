package com.aitradx.backtest
import kotlin.test.Test
import kotlin.test.assertEquals
class PerformanceMetricsTest {
 @Test fun calculatesWinRate(){ val t=listOf(BacktestTrade(1,2,10.0,11.0,1.0,1.0),BacktestTrade(2,3,11.0,10.0,1.0,-1.0)); assertEquals(50.0,PerformanceMetrics.winRatePct(t)) }
}
