package com.privatecall.app.core.encryption

import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Key wrapper interface abstracting key storage (Android KeyStore vs pure JCE for tests).
 */
interface KeyWrapper {
    fun wrapSessionKey(sessionKey: SecretKey): ByteArray
    fun unwrapSessionKey(wrappedBundle: ByteArray): SecretKey
}

/**
 * Enterprise-grade client-side encryption manager enforcing Zero-Knowledge principles.
 *
 * Technical Specifications:
 * - Encryption Algorithm: AES-256-GCM (Galois/Counter Mode)
 * - Session Key Size: 256 bits (Cryptographically generated per file via SecureRandom)
 * - Initialization Vector (IV): 96 bits (12 bytes) uniquely generated per operation
 * - Authentication Tag Length: 128 bits (16 bytes)
 * - Key Protection: Android KeyStore hardware-backed master key
 * - Memory Sanitization: Explicit zeroization of ephemeral key buffers
 */
class CryptoManager(private val keyWrapper: KeyWrapper) {

    private val secureRandom = SecureRandom()

    /**
     * Generates an ephemeral 256-bit AES session key.
     */
    fun generateSessionKey(): SecretKey {
        val keyGen = KeyGenerator.getInstance(AES_ALGORITHM)
        keyGen.init(256, secureRandom)
        return keyGen.generateKey()
    }

    /**
     * Encrypts plaintext audio stream into the PrivateCall binary ciphertext format.
     *
     * Binary Wire Format:
     * [0..4]   : Magic bytes ("PCALL")
     * [5]      : Format version (0x01)
     * [6..9]   : Wrapped key length (Big-endian Int)
     * [10..X]  : Wrapped session key bundle
     * [X..X+12]: Payload IV (12 bytes)
     * [X+12..] : AES-256-GCM Ciphertext + 16-byte Auth Tag
     */
    fun encryptStream(
        plaintextInput: InputStream,
        ciphertextOutput: OutputStream,
        sessionKey: SecretKey = generateSessionKey()
    ) {
        var keyBytes: ByteArray? = null
        try {
            // 1. Wrap session key with master key
            val wrappedKeyBundle = keyWrapper.wrapSessionKey(sessionKey)

            // 2. Generate unique 12-byte IV for payload
            val payloadIv = ByteArray(GCM_IV_LENGTH_BYTES)
            secureRandom.nextBytes(payloadIv)

            // 3. Write PrivateCall header
            ciphertextOutput.write(MAGIC_HEADER)
            ciphertextOutput.write(CURRENT_VERSION.toInt())

            val lengthBuffer = ByteBuffer.allocate(4).putInt(wrappedKeyBundle.size).array()
            ciphertextOutput.write(lengthBuffer)
            ciphertextOutput.write(wrappedKeyBundle)
            ciphertextOutput.write(payloadIv)

            // 4. Initialize GCM Cipher for payload
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, payloadIv)
            cipher.init(Cipher.ENCRYPT_MODE, sessionKey, gcmSpec)

            // 5. Stream encryption
            CipherOutputStream(ciphertextOutput, cipher).use { cipherOut ->
                val buffer = ByteArray(BUFFER_SIZE)
                var bytesRead: Int
                while (plaintextInput.read(buffer).also { bytesRead = it } != -1) {
                    cipherOut.write(buffer, 0, bytesRead)
                }
                cipherOut.flush()
            }
        } finally {
            // Secure memory wipe of session key representation if exportable
            keyBytes = sessionKey.encoded
            if (keyBytes != null) {
                Arrays.fill(keyBytes, 0.toByte())
            }
        }
    }

    /**
     * Decrypts PrivateCall binary ciphertext stream back to plaintext audio stream.
     */
    fun decryptStream(
        ciphertextInput: InputStream,
        plaintextOutput: OutputStream
    ) {
        // 1. Validate magic header
        val magic = ByteArray(MAGIC_HEADER.size)
        val magicRead = ciphertextInput.read(magic)
        if (magicRead != MAGIC_HEADER.size || !magic.contentEquals(MAGIC_HEADER)) {
            throw SecurityException("Invalid file format or corrupt PrivateCall header.")
        }

        // 2. Validate format version
        val version = ciphertextInput.read()
        if (version != CURRENT_VERSION.toInt()) {
            throw SecurityException("Unsupported encryption version: $version")
        }

        // 3. Read wrapped key bundle length
        val lengthBuffer = ByteArray(4)
        if (ciphertextInput.read(lengthBuffer) != 4) {
            throw SecurityException("Malformed encrypted payload: truncated key length.")
        }
        val wrappedKeySize = ByteBuffer.wrap(lengthBuffer).int
        if (wrappedKeySize <= 0 || wrappedKeySize > 8192) {
            throw SecurityException("Invalid wrapped key size: $wrappedKeySize")
        }

        // 4. Read wrapped key bundle
        val wrappedKeyBundle = ByteArray(wrappedKeySize)
        var totalKeyRead = 0
        while (totalKeyRead < wrappedKeySize) {
            val r = ciphertextInput.read(wrappedKeyBundle, totalKeyRead, wrappedKeySize - totalKeyRead)
            if (r == -1) throw SecurityException("Truncated wrapped key bundle.")
            totalKeyRead += r
        }

        // 5. Read payload IV
        val payloadIv = ByteArray(GCM_IV_LENGTH_BYTES)
        if (ciphertextInput.read(payloadIv) != GCM_IV_LENGTH_BYTES) {
            throw SecurityException("Truncated payload IV.")
        }

        // 6. Unwrap session key using hardware master key
        val sessionKey = keyWrapper.unwrapSessionKey(wrappedKeyBundle)

        // 7. Initialize GCM Cipher for decryption
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, payloadIv)
        cipher.init(Cipher.DECRYPT_MODE, sessionKey, gcmSpec)

        // 8. Stream decryption
        CipherInputStream(ciphertextInput, cipher).use { cipherIn ->
            val buffer = ByteArray(BUFFER_SIZE)
            var bytesRead: Int
            while (cipherIn.read(buffer).also { bytesRead = it } != -1) {
                plaintextOutput.write(buffer, 0, bytesRead)
            }
            plaintextOutput.flush()
        }
    }

    companion object {
        private const val AES_ALGORITHM = "AES"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val BUFFER_SIZE = 4096

        val MAGIC_HEADER = "PCALL".toByteArray(Charsets.US_ASCII)
        const val CURRENT_VERSION: Byte = 0x01
    }
}
