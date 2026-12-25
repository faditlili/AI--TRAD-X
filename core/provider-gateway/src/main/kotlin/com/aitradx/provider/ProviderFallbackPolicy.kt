package com.aitradx.provider
data class ProviderFallbackPolicy(val allowFallback:Boolean=false,val maximumFallbacks:Int=1) {
 init { require(maximumFallbacks in 0..3) }
}
