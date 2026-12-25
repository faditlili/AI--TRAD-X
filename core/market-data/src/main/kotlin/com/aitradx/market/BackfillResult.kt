package com.aitradx.market
data class BackfillResult(val request:BackfillRequest,val received:Int,val accepted:Int,val rejected:Int,val complete:Boolean,val source:String) {
 init { require(received>=0 && accepted>=0 && rejected>=0); require(accepted+rejected<=received); require(source.isNotBlank()) }
}
