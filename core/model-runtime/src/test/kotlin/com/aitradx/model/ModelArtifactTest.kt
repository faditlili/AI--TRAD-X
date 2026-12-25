package com.aitradx.model
import kotlin.test.Test
import kotlin.test.assertFailsWith
class ModelArtifactTest {
 @Test fun rejectsMalformedChecksum(){ assertFailsWith<IllegalArgumentException> { ModelArtifact("m","Model",ModelFormat.GGUF,"/models/m.gguf",10,"bad") } }
 @Test fun rejectsEmptyArtifact(){ assertFailsWith<IllegalArgumentException> { ModelArtifact("","",ModelFormat.GGUF,"/m",10,"a".repeat(64)) } }
}
