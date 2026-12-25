package com.aitradx.backtest
object DrawdownCalculator {
 fun maxDrawdownPct(points:List<EquityPoint>):Double {
  if(points.isEmpty()) return 0.0
  var peak=points.first().equity
  var worst=0.0
  points.forEach { p -> if(p.equity>peak) peak=p.equity; if(peak>0) worst=maxOf(worst,(peak-p.equity)/peak*100.0) }
  return worst
 }
}
