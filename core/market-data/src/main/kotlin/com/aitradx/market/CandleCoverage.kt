package com.aitradx.market
data class CandleCoverage(val expectedCount:Long,val actualCount:Long,val firstOpenTime:Long?,val lastOpenTime:Long?) {
 init { require(expectedCount>=0 && actualCount>=0); require(firstOpenTime==null || firstOpenTime>=0); require(lastOpenTime==null || lastOpenTime>=0) }
 val coverageRatio:Double get()=if(expectedCount==0L) 1.0 else (actualCount.toDouble()/expectedCount).coerceIn(0.0,1.0)
}
