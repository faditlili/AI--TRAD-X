package com.aitradx.storage
data class BackupStatus(val lastSuccessfulAt:Long?,val lastFailureCode:String?,val availableSnapshots:Int) {
 init { require(lastSuccessfulAt==null || lastSuccessfulAt>=0); require(availableSnapshots>=0) }
}
