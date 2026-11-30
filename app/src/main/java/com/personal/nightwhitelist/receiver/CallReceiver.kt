package com.personal.nightwhitelist.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import com.personal.nightwhitelist.audio.RingerController
import com.personal.nightwhitelist.data.PreferencesManager
import com.personal.nightwhitelist.util.PhoneNumberMatcher
import com.personal.nightwhitelist.util.TimeWindowHelper
import java.time.LocalTime

/**
 * Intercepts system `PHONE_STATE` broadcasts, handles Android's duplicate `RINGING` broadcast,
 * and triggers loud ringing for whitelisted callers during the active schedule window.
 */
class CallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
            return
        }

        val state = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return

        when (state) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                // Android sends two RINGING broadcasts: the first often omits EXTRA_INCOMING_NUMBER.
                // Ignore it and act on the broadcast that includes the caller's phone number.
                @Suppress("DEPRECATION")
                val incomingNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
                if (incomingNumber.isNullOrBlank()) {
                    return
                }

                val prefs = PreferencesManager.getInstance(context)
                val settings = prefs.getSettings()
                if (!settings.isMasterEnabled) {
                    return
                }

                val now = LocalTime.now()
                if (!TimeWindowHelper.isWithinWindow(now, settings.startTime, settings.endTime)) {
                    return
                }

                val matchedContact = PhoneNumberMatcher.findMatchingContact(
                    context = context,
                    incomingNumber = incomingNumber,
                    whitelist = settings.whitelistedContacts
                ) ?: return

                RingerController.onWhitelistedCallRinging(
                    context = context.applicationContext,
                    contact = matchedContact,
                    settings = settings
                )
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK,
            TelephonyManager.EXTRA_STATE_IDLE -> {
                RingerController.stopAndRestoreIfNeeded(context.applicationContext)
            }
        }
    }
}
