package com.privatecall.app.core.contacts

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import com.google.i18n.phonenumbers.Phonenumber
import com.privatecall.app.domain.model.CallClassification
import com.privatecall.app.domain.model.CallerInfo
import java.util.Locale

/**
 * Handles 100% on-device contact matching using Android Contacts Provider and Google libphonenumber.
 *
 * Privacy Guarantee:
 * - Operates entirely locally within the Android sandbox.
 * - Does NOT upload, transmit, or cache user contact lists.
 * - Queries strictly against the incoming number to determine presence.
 */
class ContactMatcher(private val context: Context) {

    private val phoneUtil = PhoneNumberUtil.getInstance()

    data class MatchResult(
        val classification: CallClassification,
        val callerInfo: CallerInfo
    )

    /**
     * Resolves incoming telephone handle into CallClassification and normalized CallerInfo.
     */
    fun match(rawNumber: String?): MatchResult {
        if (rawNumber.isNullOrBlank()) {
            return MatchResult(
                classification = CallClassification.PRIVATE_OR_UNKNOWN_ID,
                callerInfo = CallerInfo(
                    rawNumber = null,
                    normalizedE164 = null,
                    countryCode = null,
                    isPrivateOrWithheld = true
                )
            )
        }

        val defaultRegion = Locale.getDefault().country.ifEmpty { "US" }
        var normalizedE164: String? = null
        var countryCode: String? = null

        try {
            val parsedNumber: Phonenumber.PhoneNumber = phoneUtil.parse(rawNumber, defaultRegion)
            if (phoneUtil.isValidNumber(parsedNumber)) {
                normalizedE164 = phoneUtil.format(parsedNumber, PhoneNumberUtil.PhoneNumberFormat.E164)
                countryCode = parsedNumber.countryCode.toString()
            } else {
                normalizedE164 = rawNumber.trim()
            }
        } catch (e: NumberParseException) {
            Log.w(TAG, "libphonenumber parse failed for number: $rawNumber: ${e.message}")
            normalizedE164 = rawNumber.trim()
        }

        // Query Android ContactsProvider locally via PhoneLookup URI
        val contactName = queryContactNameLocally(normalizedE164 ?: rawNumber)

        val classification = if (contactName != null) {
            CallClassification.SAVED_CONTACT
        } else {
            CallClassification.UNKNOWN_NUMBER
        }

        return MatchResult(
            classification = classification,
            callerInfo = CallerInfo(
                rawNumber = rawNumber,
                normalizedE164 = normalizedE164,
                countryCode = countryCode,
                isPrivateOrWithheld = false,
                contactName = contactName
            )
        )
    }

    /**
     * Performs a targeted query against ContactsContract.PhoneLookup.
     * Returns the display name if found, or null if the number does not exist in contacts.
     */
    private fun queryContactNameLocally(phoneNumber: String): String? {
        val uri = Uri.withAppendedPath(
            ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
            Uri.encode(phoneNumber)
        )
        val projection = arrayOf(
            ContactsContract.PhoneLookup._ID,
            ContactsContract.PhoneLookup.DISPLAY_NAME
        )

        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(uri, projection, null, null, null)
            if (cursor != null && cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                if (nameIndex != -1) {
                    return cursor.getString(nameIndex)
                }
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission READ_CONTACTS not granted: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Error querying contacts provider: ${e.message}")
        } finally {
            cursor?.close()
        }
        return null
    }

    companion object {
        private const val TAG = "ContactMatcher"
    }
}
