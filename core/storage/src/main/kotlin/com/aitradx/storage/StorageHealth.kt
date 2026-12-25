package com.aitradx.storage
data class StorageHealth(val databaseReadable:Boolean,val schemaVersion:Int,val freeBytes:Long,val lastBackupAt:Long?,val integrityVerified:Boolean) {
 init { require(schemaVersion>=0 && freeBytes>=0 && (lastBackupAt==null || lastBackupAt>=0)) }
 val safeForWrites:Boolean get()=databaseReadable && integrityVerified && freeBytes>0
}
