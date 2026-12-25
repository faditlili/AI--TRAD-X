package com.aitradx.security
data class EncryptionEnvelope(val version:Int,val algorithm:String,val nonce:ByteArray,val ciphertext:ByteArray) {
 init { require(version>0 && algorithm.isNotBlank()); require(nonce.size==12); require(ciphertext.size>=16) }
}
