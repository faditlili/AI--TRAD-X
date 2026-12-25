package com.aitradx.backtest
data class ReturnSeries(val name:String,val returns:List<Double>) {
 init { require(name.isNotBlank() && returns.all{it.isFinite()}) }
}
object BenchmarkComparison {
 fun excessReturn(strategy:ReturnSeries,benchmark:ReturnSeries):Double? {
  if(strategy.returns.isEmpty() || strategy.returns.size!=benchmark.returns.size) return null
  return strategy.returns.average()-benchmark.returns.average()
 }
}
