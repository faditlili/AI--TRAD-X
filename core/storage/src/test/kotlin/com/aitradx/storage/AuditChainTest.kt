package com.aitradx.storage
import kotlin.test.Test
import kotlin.test.assertNotEquals
class AuditChainTest {
 @Test fun recordMutationChangesHash(){ val a=AuditRecord("1",1,"system","created",null,mapOf("x" to "1")); val b=a.copy(action="deleted"); assertNotEquals(AuditChain.hash("",a),AuditChain.hash("",b)) }
}
