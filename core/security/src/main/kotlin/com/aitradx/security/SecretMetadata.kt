package com.aitradx.security
data class SecretMetadata(val alias:String,val purpose:String,val createdAt:Long,val requiresUserAuthentication:Boolean,val hardwareBacked:Boolean?) {
 init { require(alias.isNotBlank() && purpose.isNotBlank() && createdAt>=0) }
}
