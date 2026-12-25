package com.aitradx.security
enum class KeyProtection { SOFTWARE,TEE,STRONGBOX,UNKNOWN }
data class SecurityPosture(val biometricAvailable:Boolean,val keyProtection:KeyProtection,val vaultConfigured:Boolean,val backupEncrypted:Boolean,val debugBuild:Boolean) {
 val protectedForSensitiveOperations:Boolean get()=biometricAvailable && keyProtection in setOf(KeyProtection.TEE,KeyProtection.STRONGBOX) && vaultConfigured && !debugBuild
}
