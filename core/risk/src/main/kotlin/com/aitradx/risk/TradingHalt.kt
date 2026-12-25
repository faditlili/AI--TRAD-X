package com.aitradx.risk
enum class HaltReason { DAILY_LOSS,DATA_INTEGRITY,NETWORK_UNTRUSTED,MANUAL,DEVICE_THERMAL,SECURITY_LOCK }
data class TradingHalt(val active:Boolean,val reason:HaltReason?,val since:Long?,val detailCode:String?) {
 init { require(if(active) reason!=null && since!=null && since>=0 else reason==null && since==null) }
}
