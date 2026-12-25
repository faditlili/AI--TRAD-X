package com.aitradx.security
data class UnlockPolicy(
 val requireUserAuthentication:Boolean=true,
 val authenticationValiditySeconds:Int=0,
 val invalidateOnBiometricEnrollment:Boolean=true
) {
 init { require(authenticationValiditySeconds>=0) }
}
