package com.aitradx.security
data class SecurityPolicy(val requireStrongBiometric:Boolean=true,val requireHardwareBackedKey:Boolean=false,val lockAfterBackgroundSeconds:Long=30,val redactDiagnostics:Boolean=true) {
 init { require(lockAfterBackgroundSeconds>=0) }
}
