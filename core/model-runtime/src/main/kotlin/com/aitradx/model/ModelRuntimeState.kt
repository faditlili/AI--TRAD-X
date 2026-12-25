package com.aitradx.model
data class ModelRuntimeState(val activeModelId:String?,val allocatedBytes:Long,val inferenceInProgress:Boolean,val lastErrorCode:String?) {
 init { require(allocatedBytes>=0); require(!inferenceInProgress || activeModelId!=null) }
}
