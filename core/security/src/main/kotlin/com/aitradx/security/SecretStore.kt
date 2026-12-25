package com.aitradx.security
interface SecretStore {
 fun create(alias:String, policy:UnlockPolicy):SecretRef
 fun encrypt(ref:SecretRef, plaintext:ByteArray):ByteArray
 fun decrypt(ref:SecretRef, ciphertext:ByteArray):ByteArray
 fun delete(ref:SecretRef)
}
