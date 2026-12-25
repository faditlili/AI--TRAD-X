package com.aitradx.backtest
import kotlin.test.Test
import kotlin.test.assertEquals
class DrawdownCalculatorTest { @Test fun computesPeakToTroughDrawdown(){ assertEquals(20.0,DrawdownCalculator.maxDrawdownPct(listOf(EquityPoint(1,100.0),EquityPoint(2,125.0),EquityPoint(3,100.0)))) } }
