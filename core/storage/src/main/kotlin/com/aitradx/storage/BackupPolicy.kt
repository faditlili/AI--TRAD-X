package com.aitradx.storage
data class BackupPolicy(val retentionCount:Int=5,val requireEncryption:Boolean=true,val verifyBeforeRestore:Boolean=true) {
 init { require(retentionCount>=1) }
}
