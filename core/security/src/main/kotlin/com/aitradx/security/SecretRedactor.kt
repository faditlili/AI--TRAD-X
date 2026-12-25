package com.aitradx.security
object SecretRedactor {
 private val patterns=listOf(Regex("(?i)(api[_-]?key|secret|token|authorization)\\s*[:=]\\s*[^\\s,;]+"))
 fun redact(input:String):String=patterns.fold(input){text,pattern->pattern.replace(text){"${it.value.substringBefore('=')}=[REDACTED]"}}
}
