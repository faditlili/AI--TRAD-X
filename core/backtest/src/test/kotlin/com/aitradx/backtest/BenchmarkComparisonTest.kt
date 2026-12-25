package com.aitradx.backtest
import kotlin.test.Test
import kotlin.test.assertEquals
class BenchmarkComparisonTest { @Test fun computesMeanExcessReturn(){ assertEquals(0.01,BenchmarkComparison.excessReturn(ReturnSeries("s",listOf(.02,.04)),ReturnSeries("b",listOf(.01,.03)) )!!,0.000001) } }
