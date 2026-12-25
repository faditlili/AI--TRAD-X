package com.aitradx.provider
data class ProviderConfig(val id:String,val endpoint:String,val model:String,val enabled:Boolean,val timeoutMillis:Long) {
 init { require(id.isNotBlank() && model.isNotBlank()); require(endpoint.startsWith("https://")); require(timeoutMillis>0) }
}
data class ProviderRequest(val prompt:String,val maxTokens:Int,val requestId:String)
data class ProviderResponse(val text:String,val inputTokens:Int?,val outputTokens:Int?,val latencyMillis:Long)
interface ProviderAdapter { val providerId:String; suspend fun complete(request:ProviderRequest):ProviderResponse }
