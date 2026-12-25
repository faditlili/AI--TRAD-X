package com.aitradx.model
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
private class FakeBackend:ModelBackend {
 override val format=ModelFormat.GGUF
 var loaded=false
 override fun load(artifact:ModelArtifact,memoryBudgetBytes:Long){loaded=true}
 override fun generate(prompt:String,maxTokens:Int)="ok"
 override fun unload(){loaded=false}
}
class ModelRuntimeTest {
 @Test fun loadsGeneratesAndUnloads(){
  val backend=FakeBackend(); val runtime=ModelRuntime(mapOf(ModelFormat.GGUF to backend))
  val artifact=ModelArtifact("m","Model",ModelFormat.GGUF,"/tmp/m.gguf",100,"a".repeat(64))
  runtime.load(artifact,200); assertEquals("ok",runtime.generate("hello",10)); runtime.unload(); assertEquals(false,backend.loaded)
 }
 @Test fun rejectsGenerationWithoutModel(){ assertFailsWith<IllegalStateException>{ModelRuntime(emptyMap()).generate("hello",2)} }
}
