package com.aitradx.storage
data class BackupManifest(val formatVersion:Int,val createdAt:Long,val appVersion:String,val payloadSha256:String,val encrypted:Boolean) {
 init { require(formatVersion>0 && createdAt>=0 && appVersion.isNotBlank()); require(payloadSha256.matches(Regex("[a-fA-F0-9]{64}"))) }
}
