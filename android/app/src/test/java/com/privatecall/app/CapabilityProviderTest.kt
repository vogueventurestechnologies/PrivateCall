package com.privatecall.app

import android.content.Context
import com.privatecall.app.core.capability.DefaultCallRecordingProvider
import com.privatecall.app.domain.model.CapabilityState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import java.io.File

class CapabilityProviderTest {

    private lateinit var mockContext: Context
    private lateinit var provider: DefaultCallRecordingProvider

    @Before
    fun setup() {
        mockContext = mock(Context::class.java)
        provider = DefaultCallRecordingProvider(mockContext)
    }

    @Test
    fun testCapabilityCheck_returnsValidReportWithStateAndReason() {
        val report = provider.checkCapability()
        assertNotNull(report.state)
        assertNotNull(report.reason)
        assertTrue(report.reason.isNotBlank())
    }

    @Test
    fun testAudioFileValidation_rejectsNonExistentOrEmptyFile() {
        val nonExistent = File("non_existent_audio.m4a")
        assertFalse(provider.validateAudioFile(nonExistent))

        val tempEmpty = File.createTempFile("test_empty", ".m4a")
        tempEmpty.deleteOnExit()
        assertFalse(provider.validateAudioFile(tempEmpty))
    }

    @Test
    fun testAudioFileValidation_acceptsValidBuffer() {
        val tempValid = File.createTempFile("test_valid", ".m4a")
        tempValid.deleteOnExit()
        tempValid.writeBytes(ByteArray(2048) { 0x01 })
        assertTrue(provider.validateAudioFile(tempValid))
    }
}
