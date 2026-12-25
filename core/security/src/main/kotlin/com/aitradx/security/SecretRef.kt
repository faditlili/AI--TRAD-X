package com.aitradx.security
/** A reference to a secret; never contains the secret material itself. */
@JvmInline value class SecretRef(val alias:String) {
 init { require(alias.isNotBlank()) }
}
