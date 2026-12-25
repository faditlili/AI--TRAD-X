package com.aitradx.storage
interface BackupRestoreCoordinator {
 suspend fun createBackup(destinationId:String,includeHistory:Boolean):BackupManifest
 suspend fun previewRestore(backupId:String):RestorePlan
 suspend fun restore(plan:RestorePlan):RestoreResult
}
