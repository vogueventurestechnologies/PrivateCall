package com.privatecall.app

import com.privatecall.app.core.encryption.CryptoManager
import com.privatecall.app.core.encryption.StandardAesKeyWrapper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random

class CryptoManagerTest {

    private lateinit var cryptoManager: CryptoManager

    @Before
    fun setup() {
        val masterKey = StandardAesKeyWrapper.createRandomMasterKey()
        val keyWrapper = StandardAesKeyWrapper(masterKey)
        cryptoManager = CryptoManager(keyWrapper)
    }

    @Test
    fun testEndToEndEncryptionAndDecryption_producesExactPlaintext() {
        // Generate random simulated audio payload (64 KB)
        val originalAudio = ByteArray(64 * 1024)
        Random(42).nextBytes(originalAudio)

        // 1. Encrypt
        val cipherOut = ByteArrayOutputStream()
        cryptoManager.encryptStream(ByteArrayInputStream(originalAudio), cipherOut)
        val ciphertext = cipherOut.toByteArray()

        assertTrue(ciphertext.size > originalAudio.size)
        // Verify magic header
        val header = ciphertext.copyOfRange(0, 5)
        assertEquals("PCALL", String(header, Charsets.US_ASCII))

        // 2. Decrypt
        val plainOut = ByteArrayOutputStream()
        cryptoManager.decryptStream(ByteArrayInputStream(ciphertext), plainOut)
        val decryptedAudio = plainOut.toByteArray()

        assertArrayEquals(originalAudio, decryptedAudio)
    }

    @Test
    fun testTamperedCiphertext_failsAuthenticationTagVerification() {
        val original = "Test audio recording bits".toByteArray()
        val cipherOut = ByteArrayOutputStream()
        cryptoManager.encryptStream(ByteArrayInputStream(original), cipherOut)
        val ciphertext = cipherOut.toByteArray()

        // Flip one byte in the payload ciphertext
        ciphertext[ciphertext.size - 5] = (ciphertext[ciphertext.size - 5].toInt() xor 0xFF).toByte()

        val plainOut = ByteArrayOutputStream()
        try {
            cryptoManager.decryptStream(ByteArrayInputStream(ciphertext), plainOut)
            fail("Expected exception when decrypting tampered ciphertext.")
        } catch (e: Exception) {
            // Success: GCM Authentication Tag check failed
            assertTrue(e is javax.crypto.AEADBadTagException || e is java.io.IOException || e is SecurityException)
        }
    }

    @Test(expected = SecurityException::class)
    fun testInvalidHeader_rejectedImmediately() {
        val corruptHeader = "BADHDR".toByteArray() + ByteArray(100)
        val plainOut = ByteArrayOutputStream()
        cryptoManager.decryptStream(ByteArrayInputStream(corruptHeader), plainOut)
    }
}
