package com.aitradx.security
enum class SecurityEventType { VAULT_LOCKED, VAULT_UNLOCKED, AUTH_FAILED, KEY_INVALIDATED, INTEGRITY_WARNING }
data class SecurityEvent(val type:SecurityEventType,val timestamp:Long,val detailCode:String)
