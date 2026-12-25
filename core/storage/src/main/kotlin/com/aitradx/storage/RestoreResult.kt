package com.aitradx.storage
data class RestoreResult(val success:Boolean,val restoredRecords:Long,val rejectedRecords:Long,val detailCode:String?) {
 init { require(restoredRecords>=0 && rejectedRecords>=0) }
}
