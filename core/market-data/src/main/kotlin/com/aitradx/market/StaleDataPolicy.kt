package com.aitradx.market
data class StaleDataPolicy(val maxAgeMillis:Long) {
 init { require(maxAgeMillis>0) }
 fun isStale(receivedAt:Long,now:Long):Boolean { require(receivedAt>=0 && now>=0); return now<receivedAt || now-receivedAt>maxAgeMillis }
}
