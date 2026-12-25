package com.aitradx.storage
import java.security.MessageDigest
import java.util.Base64
object AuditChain {
 private fun encoded(value:String)=Base64.getEncoder().encodeToString(value.toByteArray(Charsets.UTF_8))
 fun hash(previousHash:String,record:AuditRecord):String {
  require(previousHash.isEmpty() || previousHash.matches(Regex("[a-fA-F0-9]{64}")))
  val fields=listOf(previousHash,record.id,record.occurredAt.toString(),record.actor,record.action,record.subject.orEmpty())+
   record.details.toSortedMap().flatMap{listOf(it.key,it.value)}
  val canonical=fields.joinToString("."){encoded(it)}
  return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
 }
}
