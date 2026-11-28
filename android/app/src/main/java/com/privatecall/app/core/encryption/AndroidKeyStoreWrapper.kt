package com.privatecall.app.core.encryption

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Production Android KeyStore wrapper.
 * Generates and stores a 256-bit AES master key in hardware TEE / StrongBox.
 */
class AndroidKeyStoreWrapper(private val keyAlias: String = MASTER_KEY_ALIAS) : KeyWrapper {

    private val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    private val secureRandom = SecureRandom()

    init {
        ensureMasterKeyExists()
    }

    private fun ensureMasterKeyExists() {
        if (!keyStore.containsAlias(keyAlias)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_AES,
                ANDROID_KEYSTORE
            )
            val builder = KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)

            keyGenerator.init(builder.build())
            keyGenerator.generateKey()
        }
    }

    private fun getMasterKey(): SecretKey {
        val entry = keyStore.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry
            ?: throw IllegalStateException("Master key not found in AndroidKeyStore")
        return entry.secretKey
    }

    override fun wrapSessionKey(sessionKey: SecretKey): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getMasterKey())
        val iv = cipher.iv
        val encryptedKey = cipher.doFinal(sessionKey.encoded)

        return ByteBuffer.allocate(iv.size + encryptedKey.size)
            .put(iv)
            .put(encryptedKey)
            .array()
    }

    override fun unwrapSessionKey(wrappedBundle: ByteArray): SecretKey {
        if (wrappedBundle.size < 12 + 16) {
            throw SecurityException("Truncated key bundle in AndroidKeyStore unwrap.")
        }
        val iv = ByteArray(12)
        val encryptedKey = ByteArray(wrappedBundle.size - 12)

        val buf = ByteBuffer.wrap(wrappedBundle)
        buf.get(iv)
        buf.get(encryptedKey)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getMasterKey(), GCMParameterSpec(128, iv))
        val rawKey = cipher.doFinal(encryptedKey)

        return SecretKeySpec(rawKey, "AES")
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "PrivateCallMasterKey_v1"
    }
}
