package com.aitradx.storage
import java.security.MessageDigest
object BackupVerifier {
 fun sha256(bytes:ByteArray):String=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
 fun verify(bytes:ByteArray,manifest:BackupManifest):Boolean=MessageDigest.isEqual(sha256(bytes).toByteArray(),manifest.payloadSha256.lowercase().toByteArray())
}
