package com.aitradx.storage
import kotlin.test.Test
import kotlin.test.assertEquals
class AuditRecordSanitizerTest {
 @Test fun redactsSensitiveFields(){ val r=AuditRecord("1",1,"app","config",null,mapOf("api_key" to "secret","mode" to "paper")); val s=AuditRecordSanitizer.sanitize(r); assertEquals("[REDACTED]",s.details["api_key"]); assertEquals("paper",s.details["mode"]) }
}
