package com.aitradx.model
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
class ModelArtifactVerifierTest {
 @Test fun verifiesKnownBytes(){
  val file=File.createTempFile("aitradx","model")
  try {
   file.writeBytes("model-fixture".toByteArray())
   val hash=MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString(""){"%02x".format(it)}
   assertTrue(ModelArtifactVerifier.verify(file,hash))
   assertFalse(ModelArtifactVerifier.verify(file,"0".repeat(64)))
  } finally { file.delete() }
 }
}
