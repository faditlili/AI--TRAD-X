package com.aitradx.model
enum class ModelFormat { GGUF, MLC, LITERT, UNKNOWN }
data class ModelArtifact(val id:String,val displayName:String,val format:ModelFormat,val localPath:String,val sizeBytes:Long,val sha256:String) {
 init { require(id.isNotBlank() && displayName.isNotBlank()); require(localPath.isNotBlank()); require(sizeBytes>0); require(sha256.matches(Regex("[a-fA-F0-9]{64}"))) }
}
