package com.aitradx.model
import java.io.File
import java.security.MessageDigest
object ModelArtifactVerifier {
 fun sha256(file:File):String {
  require(file.isFile && file.canRead()) { "model artifact is not readable" }
  val digest=MessageDigest.getInstance("SHA-256")
  file.inputStream().buffered().use { input ->
   val buffer=ByteArray(64*1024)
   while(true){ val read=input.read(buffer); if(read<0) break; digest.update(buffer,0,read) }
  }
  return digest.digest().joinToString("") { "%02x".format(it) }
 }
 fun verify(file:File,expectedHex:String):Boolean {
  if(!expectedHex.matches(Regex("[a-fA-F0-9]{64}"))) return false
  val actual=sha256(file)
  return MessageDigest.isEqual(actual.lowercase().toByteArray(),expectedHex.lowercase().toByteArray())
 }
}
