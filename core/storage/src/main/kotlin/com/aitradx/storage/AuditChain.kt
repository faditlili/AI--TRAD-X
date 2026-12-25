package com.aitradx.storage
import java.security.MessageDigest
object AuditChain {
 fun hash(previousHash:String,record:AuditRecord):String {
  require(previousHash.isEmpty() || previousHash.matches(Regex("[a-fA-F0-9]{64}")))
  val canonical=listOf(previousHash,record.id,record.occurredAt.toString(),record.actor,record.action,record.subject.orEmpty(),record.details.toSortedMap().entries.joinToString("|"){"${it.key}=${it.value}"}).joinToString("\n")
  return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8)).joinToString(""){"%02x".format(it)}
 }
}
