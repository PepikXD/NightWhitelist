package com.personal.nightwhitelist.util

import android.content.Context
import android.os.Build
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import com.personal.nightwhitelist.model.WhitelistedContact
import java.util.Locale

/**
 * Matches incoming caller numbers against saved whitelist numbers while tolerating
 * formatting differences and country prefixes (e.g., `+420 123 456 789` vs `123456789`).
 */
object PhoneNumberMatcher {

    /**
     * Returns true if [incomingNumber] and [savedNumber] refer to the same phone number.
     */
    fun matches(context: Context, incomingNumber: String?, savedNumber: String?): Boolean {
        val incoming = incomingNumber?.trim().orEmpty()
        val saved = savedNumber?.trim().orEmpty()
        if (incoming.isEmpty() || saved.isEmpty()) {
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val countryIso = resolveCountryIso(context)
            if (countryIso != null) {
                try {
                    if (PhoneNumberUtils.areSamePhoneNumber(incoming, saved, countryIso)) {
                        return true
                    }
                } catch (_: IllegalArgumentException) {
                    // Fall through to loose caller-ID comparison if ISO or input is malformed.
                }
            }
        }

        // Covers API 26-30 and SIM-less/cross-country cases where one side omits the country prefix.
        @Suppress("DEPRECATION")
        return PhoneNumberUtils.compare(incoming, saved)
    }

    /**
     * Finds the first matching [WhitelistedContact] for [incomingNumber], or null if none match.
     */
    fun findMatchingContact(
        context: Context,
        incomingNumber: String?,
        whitelist: List<WhitelistedContact>
    ): WhitelistedContact? {
        if (incomingNumber.isNullOrBlank()) {
            return null
        }
        return whitelist.firstOrNull { contact ->
            matches(context, incomingNumber, contact.phoneNumber)
        }
    }

    private fun resolveCountryIso(context: Context): String? {
        val telephonyManager =
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val candidates = listOf(
            telephonyManager?.networkCountryIso,
            telephonyManager?.simCountryIso,
            Locale.getDefault().country
        )
        return candidates
            .firstOrNull { !it.isNullOrBlank() && it.trim().length == 2 }
            ?.trim()
            ?.lowercase(Locale.ROOT)
    }
}
