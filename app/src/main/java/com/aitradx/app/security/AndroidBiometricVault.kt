package com.aitradx.app.security

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.security.keystore.KeyPermanentlyInvalidatedException
import java.io.ByteArrayOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Biometric-gated AES-256-GCM vault.
 * Cipher operations are performed only after BiometricPrompt authenticates the CryptoObject.
 * The caller must keep plaintext out of logs, saved state and analytics.
 */
class AndroidBiometricVault(
    private val activity: FragmentActivity,
    private val alias: String = "aitradx.local.vault.v1"
) {
    private val executor = ContextCompat.getMainExecutor(activity)

    fun canAuthenticate(): Boolean =
        BiometricManager.from(activity).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS

    fun encrypt(plaintext: ByteArray, callback: (Result<ByteArray>) -> Unit) {
        if (plaintext.isEmpty()) {
            callback(Result.failure(IllegalArgumentException("empty payload")))
            return
        }
        runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            authenticate(cipher, "Unlock to protect local data") { result ->
                callback(result.map { encrypted ->
                    val iv = encrypted.iv ?: error("missing GCM IV")
                    require(iv.size == GCM_IV_BYTES)
                    ByteArrayOutputStream().use { output ->
                        output.write(FORMAT_VERSION)
                        output.write(iv.size)
                        output.write(iv)
                        output.write(encrypted.doFinal(plaintext))
                        output.toByteArray()
                    }
                })
            }
        }.onFailure { callback(Result.failure(it)) }
    }

    fun decrypt(envelope: ByteArray, callback: (Result<ByteArray>) -> Unit) {
        runCatching {
            require(envelope.size > 2 + GCM_IV_BYTES + GCM_TAG_BYTES) { "invalid vault envelope" }
            require(envelope[0].toInt() == FORMAT_VERSION) { "unsupported vault envelope version" }
            val ivLength = envelope[1].toInt() and 0xff
            require(ivLength == GCM_IV_BYTES) { "invalid GCM nonce length" }
            val iv = envelope.copyOfRange(2, 2 + ivLength)
            val ciphertext = envelope.copyOfRange(2 + ivLength, envelope.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            authenticate(cipher, "Authenticate to open protected data") { result ->
                callback(result.map { authenticatedCipher -> authenticatedCipher.doFinal(ciphertext) })
            }
        }.onFailure { callback(Result.failure(it)) }
    }

    private fun authenticate(
        cipher: Cipher,
        subtitle: String,
        callback: (Result<Cipher>) -> Unit
    ) {
        if (!canAuthenticate()) {
            callback(Result.failure(IllegalStateException("strong biometric authentication unavailable")))
            return
        }
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    val authenticatedCipher = result.cryptoObject?.cipher
                    if (authenticatedCipher == null) {
                        callback(Result.failure(IllegalStateException("authenticated cipher missing")))
                    } else {
                        callback(Result.success(authenticatedCipher))
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    callback(Result.failure(IllegalStateException("authentication failed: $errorCode")))
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("AI-TRAD-X secure vault")
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
    }

    private fun getOrCreateKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                } else {
                    setUserAuthenticationValidityDurationSeconds(-1)
                }
            }
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val FORMAT_VERSION = 1
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = GCM_TAG_BITS / 8
    }
}
