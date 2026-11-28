package com.privatecall.app

import android.content.ContentResolver
import android.content.Context
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import com.privatecall.app.core.contacts.ContactMatcher
import com.privatecall.app.domain.model.CallClassification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock

class ContactMatcherTest {

    private lateinit var mockContext: Context
    private lateinit var mockResolver: ContentResolver
    private lateinit var contactMatcher: ContactMatcher

    @Before
    fun setup() {
        mockContext = mock(Context::class.java)
        mockResolver = mock(ContentResolver::class.java)
        `when`(mockContext.contentResolver).thenReturn(mockResolver)
        contactMatcher = ContactMatcher(mockContext)
    }

    @Test
    fun testWithheldOrNullNumber_returnsPrivateOrUnknownId() {
        val resultNull = contactMatcher.match(null)
        assertEquals(CallClassification.PRIVATE_OR_UNKNOWN_ID, resultNull.classification)
        assertTrue(resultNull.callerInfo.isPrivateOrWithheld)
        assertNull(resultNull.callerInfo.rawNumber)

        val resultBlank = contactMatcher.match("   ")
        assertEquals(CallClassification.PRIVATE_OR_UNKNOWN_ID, resultBlank.classification)
        assertTrue(resultBlank.callerInfo.isPrivateOrWithheld)
    }

    @Test
    fun testSavedContact_returnsSavedContactClassification() {
        val testNumber = "+15551234567"

        // Mock cursor returning contact display name
        val cursor = MatrixCursor(arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.DISPLAY_NAME))
        cursor.addRow(arrayOf(1L, "Alice Smith"))

        `when`(mockResolver.query(any(Uri::class.java), any(), any(), any(), any())).thenReturn(cursor)

        val result = contactMatcher.match(testNumber)
        assertEquals(CallClassification.SAVED_CONTACT, result.classification)
        assertEquals("Alice Smith", result.callerInfo.contactName)
    }

    @Test
    fun testUnknownNumber_returnsUnknownNumberClassification() {
        val testNumber = "+15559876543"

        // Mock empty cursor (no match in contacts)
        val emptyCursor = MatrixCursor(arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.DISPLAY_NAME))
        `when`(mockResolver.query(any(Uri::class.java), any(), any(), any(), any())).thenReturn(emptyCursor)

        val result = contactMatcher.match(testNumber)
        assertEquals(CallClassification.UNKNOWN_NUMBER, result.classification)
        assertNull(result.callerInfo.contactName)
    }

    @Test
    fun testInternationalNumber_normalizesE164Format() {
        val rawNumber = "+44 20 7946 0912"
        val emptyCursor = MatrixCursor(arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.DISPLAY_NAME))
        `when`(mockResolver.query(any(Uri::class.java), any(), any(), any(), any())).thenReturn(emptyCursor)

        val result = contactMatcher.match(rawNumber)
        assertNotNull(result.callerInfo.normalizedE164)
        assertEquals("+442079460912", result.callerInfo.normalizedE164)
        assertEquals("44", result.callerInfo.countryCode)
    }
}
