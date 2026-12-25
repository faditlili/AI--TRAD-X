package com.aitradx.storage
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.test.assertFalse
class AuditVerifierTest {
 @Test fun detectsTamperedRecord(){
  val a=AuditRecord("1",1,"system","open",null,emptyMap()); val hash=AuditChain.hash("",a)
  assertTrue(AuditVerifier.verify(listOf(a),listOf(hash)))
  assertFalse(AuditVerifier.verify(listOf(a.copy(action="close")),listOf(hash)))
 }
}
