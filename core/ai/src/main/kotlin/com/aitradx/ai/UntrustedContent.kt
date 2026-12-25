package com.aitradx.ai
data class UntrustedContent(val source:String,val text:String,val receivedAt:Long) {
 init { require(source.isNotBlank() && receivedAt>=0) }
}
