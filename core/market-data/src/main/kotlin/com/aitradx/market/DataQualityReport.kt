package com.aitradx.market
data class DataQualityReport(val symbol:MarketSymbol,val interval:CandleInterval,val checkedAt:Long,val candleCount:Int,val findings:List<IntegrityFinding>) {
 val isUsable:Boolean get()=findings.none{it.kind==IntegrityKind.INVALID || it.kind==IntegrityKind.GAP || it.kind==IntegrityKind.DUPLICATE || it.kind==IntegrityKind.OUT_OF_ORDER}
}
