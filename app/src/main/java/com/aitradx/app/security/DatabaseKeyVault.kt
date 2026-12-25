package com.aitradx.app.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyFactory
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Wraps a random SQLCipher key with a non-exportable Android Keystore AES key. */
class DatabaseKeyVault(context:Context,private val alias:String="aitradx.db.wrap.v1") {
    private val appContext=context.applicationContext
    private val keyFile=AtomicFile(File(appContext.noBackupFilesDir,"aitradx/database-key.v1"))
    private val databaseFile=appContext.getDatabasePath("aitradx-encrypted.db")

    @Synchronized fun loadOrCreate():ByteArray {
        keyFile.baseFile.parentFile?.mkdirs()
        val backupFile=File(keyFile.baseFile.path+".bak")
        if(keyFile.baseFile.exists() || backupFile.exists()) return decrypt(keyFile.readFully())
        check(!databaseFile.exists() || databaseFile.length()==0L) {
            "encrypted database exists but its key envelope is missing; recovery required"
        }
        val databaseKey=ByteArray(KEY_BYTES).also(SecureRandom()::nextBytes)
        val output=keyFile.startWrite()
        try { output.write(encrypt(databaseKey)); keyFile.finishWrite(output) }
        catch(t:Throwable){ keyFile.failWrite(output); databaseKey.fill(0); throw t }
        return databaseKey
    }

    fun isWrappingKeyHardwareBacked():Boolean? = runCatching {
        val store=KeyStore.getInstance(KEYSTORE).apply{load(null)}
        val key=store.getKey(alias,null) as? SecretKey ?: return null
        val factory=KeyFactory.getInstance(key.algorithm,KEYSTORE)
        val info=factory.getKeySpec(key,KeyInfo::class.java) as KeyInfo
        info.isInsideSecureHardware
    }.getOrNull()

    private fun encrypt(plain:ByteArray):ByteArray {
        val cipher=Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE,wrappingKey())
        return byteArrayOf(FORMAT_VERSION.toByte())+cipher.iv+cipher.doFinal(plain)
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
        generator.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(false)
            .build())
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
