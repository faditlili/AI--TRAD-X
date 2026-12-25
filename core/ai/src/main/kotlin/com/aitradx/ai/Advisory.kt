package com.aitradx.ai
data class AdvisoryRequest(val subject:String,val context:Map<String,String>)
data class AdvisoryResponse(val summary:String,val confidence:Double,val warnings:List<String>) {
 init { require(confidence in 0.0..1.0) }
}
interface AdvisoryEngine { suspend fun analyze(request:AdvisoryRequest):AdvisoryResponse }
