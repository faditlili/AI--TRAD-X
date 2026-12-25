package com.aitradx.storage
object AuditRecordSanitizer {
 private val sensitive=Regex("(?i).*(key|secret|token|password|authorization|credential).*")
 fun sanitize(record:AuditRecord):AuditRecord=record.copy(details=record.details.mapValues{(key,value)->if(sensitive.matches(key)) "[REDACTED]" else value})
}
