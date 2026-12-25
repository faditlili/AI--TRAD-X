package com.aitradx.model
class ModelRuntime(private val backends:Map<ModelFormat,ModelBackend>) {
 private var active:ModelArtifact?=null
 @Synchronized fun load(artifact:ModelArtifact,budgetBytes:Long) {
  require(budgetBytes>0)
  val backend=backends[artifact.format] ?: error("unsupported model format")
  if(active?.id==artifact.id) return
  active?.let { backends[it.format]?.unload() }
  active=null
  backend.load(artifact,budgetBytes)
  active=artifact
 }
 @Synchronized fun generate(prompt:String,maxTokens:Int):String {
  require(prompt.isNotBlank() && maxTokens>0)
  val artifact=active ?: error("no model loaded")
  return backends.getValue(artifact.format).generate(prompt,maxTokens)
 }
 @Synchronized fun unload() { active?.let{backends[it.format]?.unload()}; active=null }
}
