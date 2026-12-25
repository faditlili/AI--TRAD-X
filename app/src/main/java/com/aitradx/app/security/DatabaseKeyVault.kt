package com.aitradx.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Wraps a random SQLCipher key with a non-exportable Android Keystore AES key.
 * The wrapped key is stored only under noBackupFilesDir. Corruption fails closed;
 * this class never silently creates a replacement key for an existing database.
 */
class DatabaseKeyVault(context:Context,private val alias:String="aitradx.db.wrap.v1") {
    private val keyFile=AtomicFile(File(context.noBackupFilesDir,"aitradx/database-key.v1"))
    @Synchronized fun loadOrCreate():ByteArray {
        if(keyFile.baseFile.exists()) return decrypt(keyFile.readFully())
        val databaseKey=ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        val wrapped=encrypt(databaseKey)
        val output=keyFile.startWrite()
        try { output.write(wrapped); keyFile.finishWrite(output) }
        catch(t:Throwable){ keyFile.failWrite(output); databaseKey.fill(0); throw t }
        return databaseKey
    }

    private fun encrypt(plain:ByteArray):ByteArray {
        val cipher=Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE,wrappingKey())
        val iv=cipher.iv
        val body=cipher.doFinal(plain)
        return byteArrayOf(FORMAT_VERSION.toByte())+iv+body
    }

    private fun decrypt(envelope:ByteArray):ByteArray {
        require(envelope.size>1+IV_BYTES+TAG_BYTES) { "database key envelope is truncated" }
        require(envelope[0].toInt()==FORMAT_VERSION) { "unsupported database key envelope" }
        val iv=envelope.copyOfRange(1,1+IV_BYTES)
        val body=envelope.copyOfRange(1+IV_BYTES,envelope.size)
        val cipher=Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE,wrappingKey(),GCMParameterSpec(TAG_BITS,iv))
        return cipher.doFinal(body)
    }

    private fun wrappingKey():SecretKey {
        val store=KeyStore.getInstance(KEYSTORE).apply{load(null)}
        (store.getKey(alias,null) as? SecretKey)?.let{return it}
        val generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    companion object {
        private const val KEYSTORE="AndroidKeyStore"
        private const val TRANSFORMATION="AES/GCM/NoPadding"
        private const val FORMAT_VERSION=1
        private const val KEY_BYTES=32
        private const val IV_BYTES=12
        private const val TAG_BITS=128
        private const val TAG_BYTES=TAG_BITS/8
    }
}
