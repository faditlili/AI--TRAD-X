package com.aitradx.model
enum class ModelState { DISCOVERED,VERIFYING,READY,LOADING,LOADED,UNLOADING,FAILED,QUARANTINED }
data class ModelStatus(val artifactId:String,val state:ModelState,val detailCode:String?=null,val updatedAt:Long)
