package com.aitradx.market
enum class MarketConnectionState { DISCONNECTED,CONNECTING,CONNECTED,DEGRADED,RECONNECTING,FAILED }
data class ConnectionSnapshot(val state:MarketConnectionState,val changedAt:Long,val detailCode:String?)
