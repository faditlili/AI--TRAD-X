package com.aitradx.risk
class RiskCircuit {
 @Volatile private var halt:TradingHalt=TradingHalt(false,null,null,null)
 @Synchronized fun current()=halt
 @Synchronized fun engage(reason:HaltReason,now:Long,detailCode:String){ require(now>=0 && detailCode.isNotBlank()); halt=TradingHalt(true,reason,now,detailCode) }
 @Synchronized fun resetByUser(){ halt=TradingHalt(false,null,null,null) }
}
