package com.aitradx.model
interface ModelBackend {
 val format:ModelFormat
 fun load(artifact:ModelArtifact,memoryBudgetBytes:Long)
 fun generate(prompt:String,maxTokens:Int):String
 fun unload()
}
