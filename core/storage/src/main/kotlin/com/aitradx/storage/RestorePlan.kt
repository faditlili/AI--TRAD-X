package com.aitradx.storage
data class RestorePlan(val backupId:String,val targetSchemaVersion:Int,val previewRequired:Boolean=true,val replaceExisting:Boolean=false) { init { require(backupId.isNotBlank() && targetSchemaVersion>0) } }
