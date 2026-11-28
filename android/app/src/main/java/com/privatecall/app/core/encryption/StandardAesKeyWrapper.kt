package com.privatecall.app.core.encryption

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Standard JCE-based KeyWrapper for unit tests and JVM validation.
 */
class StandardAesKeyWrapper(private val masterKey: SecretKey) : KeyWrapper {

    private val secureRandom = SecureRandom()

    override fun wrapSessionKey(sessionKey: SecretKey): ByteArray {
        val iv = ByteArray(12)
        secureRandom.nextBytes(iv)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
        val encryptedKey = cipher.doFinal(sessionKey.encoded)

        // Bundle: [IV 12 bytes] + [Encrypted Key bytes with Tag]
        return ByteBuffer.allocate(iv.size + encryptedKey.size)
            .put(iv)
            .put(encryptedKey)
            .array()
    }

    override fun unwrapSessionKey(wrappedBundle: ByteArray): SecretKey {
        if (wrappedBundle.size < 12 + 16) {
            throw SecurityException("Invalid wrapped key bundle length.")
        }
        val iv = ByteArray(12)
        val encryptedKey = ByteArray(wrappedBundle.size - 12)

        val buf = ByteBuffer.wrap(wrappedBundle)
        buf.get(iv)
        buf.get(encryptedKey)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(128, iv))
        val rawKey = cipher.doFinal(encryptedKey)

        return SecretKeySpec(rawKey, "AES")
    }

    companion object {
        fun createRandomMasterKey(): SecretKey {
            val keyGen = KeyGenerator.getInstance("AES")
            keyGen.init(256)
            return keyGen.generateKey()
        }
    }
}
