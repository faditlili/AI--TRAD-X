package com.aitradx.market
data class FeedRecoveryState(val lastEventTime:Long?,val lastPersistedOpenTime:Long?,val reconnectAttempts:Int,val lastFailureCode:String?) {
 init { require(lastEventTime==null || lastEventTime>=0); require(lastPersistedOpenTime==null || lastPersistedOpenTime>=0); require(reconnectAttempts>=0) }
}
