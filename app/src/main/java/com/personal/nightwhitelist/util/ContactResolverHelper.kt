package com.personal.nightwhitelist.util

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract

/**
 * Data extracted from a picked Android contact entry.
 */
data class ResolvedContact(
    val name: String,
    val numbers: List<String>
)

/**
 * Resolves display name and deduplicated phone numbers from a [ContactsContract] contact URI.
 */
object ContactResolverHelper {

    /**
     * Queries the system Contacts provider for the contact referenced by [contactUri].
     * Requires `READ_CONTACTS` permission to already be granted.
     */
    fun resolveContactUri(context: Context, contactUri: Uri): ResolvedContact? {
        val contentResolver = context.contentResolver
        var contactId: String? = null
        var displayName = ""

        val contactProjection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME
        )

        contentResolver.query(contactUri, contactProjection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                if (idIdx >= 0) {
                    contactId = cursor.getString(idIdx)
                }
                if (nameIdx >= 0) {
                    displayName = cursor.getString(nameIdx)?.trim().orEmpty()
                }
            }
        }

        val resolvedId = contactId ?: return null
        val uniqueNumbers = mutableListOf<String>()

        val phoneProjection = arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER)
        val selection = "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?"
        val selectionArgs = arrayOf(resolvedId)

        contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            phoneProjection,
            selection,
            selectionArgs,
            null
        )?.use { phoneCursor ->
            val numberIdx =
                phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (phoneCursor.moveToNext()) {
                if (numberIdx >= 0) {
                    val rawNumber = phoneCursor.getString(numberIdx)?.trim().orEmpty()
                    if (rawNumber.isNotEmpty() && uniqueNumbers.none { existing ->
                            PhoneNumberMatcher.matches(context, existing, rawNumber)
                        }
                    ) {
                        uniqueNumbers.add(rawNumber)
                    }
                }
            }
        }

        return ResolvedContact(
            name = displayName,
            numbers = uniqueNumbers
        )
    }
}
