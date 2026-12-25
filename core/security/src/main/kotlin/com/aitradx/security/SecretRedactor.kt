package com.aitradx.security
object SecretRedactor {
 private val pattern=Regex("(?i)(api[_-]?key|secret|token|authorization)\\s*[:=]\\s*[^\\s,;]+")
 fun redact(input:String):String=pattern.replace(input) { match -> "${match.groupValues[1]}=[REDACTED]" }
}
