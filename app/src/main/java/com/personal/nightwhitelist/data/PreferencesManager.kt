package com.personal.nightwhitelist.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import com.personal.nightwhitelist.model.WhitelistedContact
import com.personal.nightwhitelist.util.PhoneNumberMatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalTime

/**
 * User-configurable NightWhitelist settings persisted in SharedPreferences.
 */
data class AppSettings(
    val isMasterEnabled: Boolean = true,
    val startHour: Int = 22,
    val startMinute: Int = 0,
    val endHour: Int = 7,
    val endMinute: Int = 0,
    val useFallbackRinger: Boolean = true,
    val fallbackVolumePercent: Int = 85,
    val whitelistedContacts: List<WhitelistedContact> = emptyList()
) {
    val startTime: LocalTime
        get() = LocalTime.of(startHour.coerceIn(0, 23), startMinute.coerceIn(0, 59))

    val endTime: LocalTime
        get() = LocalTime.of(endHour.coerceIn(0, 23), endMinute.coerceIn(0, 59))
}

/**
 * Persisted audio state saved prior to overriding ringer mode so Vibrate/DND can be
 * reliably restored even if the app process restarts between RINGING and IDLE.
 */
data class OverrideSnapshot(
    val wasOverridden: Boolean = false,
    val savedRingerMode: Int = AudioManager.RINGER_MODE_VIBRATE,
    val savedRingVolume: Int = -1,
    val savedAlarmVolume: Int = -1,
    val savedInterruptionFilter: Int = -1
)

/**
 * Central SharedPreferences storage manager exposing reactive state flows for the UI
 * and synchronous commits for override snapshots handled by [com.personal.nightwhitelist.receiver.CallReceiver].
 */
class PreferencesManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settingsFlow = MutableStateFlow(readSettings())
    val settingsFlow: StateFlow<AppSettings> = _settingsFlow.asStateFlow()

    private val _wasOverriddenFlow = MutableStateFlow(prefs.getBoolean(KEY_WAS_OVERRIDDEN, false))
    val wasOverriddenFlow: StateFlow<Boolean> = _wasOverriddenFlow.asStateFlow()

    // Keep a strong reference because SharedPreferences holds listeners in a WeakHashMap.
    private val preferenceChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            _settingsFlow.value = readSettings()
            _wasOverriddenFlow.value = prefs.getBoolean(KEY_WAS_OVERRIDDEN, false)
        }

    init {
        prefs.registerOnSharedPreferenceChangeListener(preferenceChangeListener)
    }

    fun getSettings(): AppSettings = readSettings()

    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
        _settingsFlow.value = readSettings()
    }

    fun setStartTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_START_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_START_MINUTE, minute.coerceIn(0, 59))
            .apply()
        _settingsFlow.value = readSettings()
    }

    fun setEndTime(hour: Int, minute: Int) {
        prefs.edit()
            .putInt(KEY_END_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_END_MINUTE, minute.coerceIn(0, 59))
            .apply()
        _settingsFlow.value = readSettings()
    }

    fun setUseFallbackRinger(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_FALLBACK_RINGER, enabled).apply()
        _settingsFlow.value = readSettings()
    }

    fun setFallbackVolumePercent(percent: Int) {
        prefs.edit().putInt(KEY_FALLBACK_VOLUME_PERCENT, percent.coerceIn(10, 100)).apply()
        _settingsFlow.value = readSettings()
    }

    /**
     * Adds a contact to the whitelist if no equivalent phone number already exists.
     * Returns true if added, or false if the number was blank or already whitelisted.
     */
    @Synchronized
    fun addContact(context: Context, name: String, phoneNumber: String): Boolean {
        val cleanedNumber = phoneNumber.trim()
        if (cleanedNumber.isEmpty()) {
            return false
        }
        val currentList = readWhitelist()
        val alreadyExists = currentList.any { existing ->
            PhoneNumberMatcher.matches(context, existing.phoneNumber, cleanedNumber)
        }
        if (alreadyExists) {
            return false
        }
        val updated = currentList + WhitelistedContact(
            name = name.trim(),
            phoneNumber = cleanedNumber
        )
        saveWhitelist(updated)
        _settingsFlow.value = readSettings()
        return true
    }

    @Synchronized
    fun removeContact(contactId: String) {
        val updated = readWhitelist().filterNot { it.id == contactId }
        saveWhitelist(updated)
        _settingsFlow.value = readSettings()
    }

    fun getOverrideSnapshot(): OverrideSnapshot = OverrideSnapshot(
        wasOverridden = prefs.getBoolean(KEY_WAS_OVERRIDDEN, false),
        savedRingerMode = prefs.getInt(KEY_SAVED_RINGER_MODE, AudioManager.RINGER_MODE_VIBRATE),
        savedRingVolume = prefs.getInt(KEY_SAVED_RING_VOLUME, -1),
        savedAlarmVolume = prefs.getInt(KEY_SAVED_ALARM_VOLUME, -1),
        savedInterruptionFilter = prefs.getInt(KEY_SAVED_INTERRUPTION_FILTER, -1)
    )

    /**
     * Persists the pre-override audio state synchronously with commit() so it survives
     * immediate BroadcastReceiver process termination.
     */
    @SuppressLint("ApplySharedPref")
    fun saveOverrideSnapshot(
        ringerMode: Int,
        ringVolume: Int,
        alarmVolume: Int,
        interruptionFilter: Int
    ) {
        prefs.edit()
            .putBoolean(KEY_WAS_OVERRIDDEN, true)
            .putInt(KEY_SAVED_RINGER_MODE, ringerMode)
            .putInt(KEY_SAVED_RING_VOLUME, ringVolume)
            .putInt(KEY_SAVED_ALARM_VOLUME, alarmVolume)
            .putInt(KEY_SAVED_INTERRUPTION_FILTER, interruptionFilter)
            .commit()
        _wasOverriddenFlow.value = true
    }

    /**
     * Clears the override flag synchronously with commit() after restoring system audio state.
     */
    @SuppressLint("ApplySharedPref")
    fun clearOverrideSnapshot() {
        prefs.edit()
            .putBoolean(KEY_WAS_OVERRIDDEN, false)
            .remove(KEY_SAVED_RINGER_MODE)
            .remove(KEY_SAVED_RING_VOLUME)
            .remove(KEY_SAVED_ALARM_VOLUME)
            .remove(KEY_SAVED_INTERRUPTION_FILTER)
            .commit()
        _wasOverriddenFlow.value = false
    }

    private fun readSettings(): AppSettings = AppSettings(
        isMasterEnabled = prefs.getBoolean(KEY_MASTER_ENABLED, true),
        startHour = prefs.getInt(KEY_START_HOUR, 22),
        startMinute = prefs.getInt(KEY_START_MINUTE, 0),
        endHour = prefs.getInt(KEY_END_HOUR, 7),
        endMinute = prefs.getInt(KEY_END_MINUTE, 0),
        useFallbackRinger = prefs.getBoolean(KEY_USE_FALLBACK_RINGER, true),
        fallbackVolumePercent = prefs.getInt(KEY_FALLBACK_VOLUME_PERCENT, 85),
        whitelistedContacts = readWhitelist()
    )

    private fun readWhitelist(): List<WhitelistedContact> {
        val rawJson = prefs.getString(KEY_WHITELIST_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(rawJson)
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val id = obj.optString(JSON_ID)
                    val name = obj.optString(JSON_NAME)
                    val phoneNumber = obj.optString(JSON_NUMBER)
                    if (id.isBlank() || phoneNumber.isBlank()) {
                        continue
                    }
                    add(WhitelistedContact(id = id, name = name, phoneNumber = phoneNumber))
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun saveWhitelist(contacts: List<WhitelistedContact>) {
        val array = JSONArray()
        contacts.forEach { contact ->
            val obj = JSONObject().apply {
                put(JSON_ID, contact.id)
                put(JSON_NAME, contact.name)
                put(JSON_NUMBER, contact.phoneNumber)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_WHITELIST_JSON, array.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "night_whitelist_prefs"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_START_HOUR = "start_hour"
        private const val KEY_START_MINUTE = "start_minute"
        private const val KEY_END_HOUR = "end_hour"
        private const val KEY_END_MINUTE = "end_minute"
        private const val KEY_USE_FALLBACK_RINGER = "use_fallback_ringer"
        private const val KEY_FALLBACK_VOLUME_PERCENT = "fallback_volume_percent"
        private const val KEY_WHITELIST_JSON = "whitelist_json"

        private const val KEY_WAS_OVERRIDDEN = "was_overridden"
        private const val KEY_SAVED_RINGER_MODE = "saved_ringer_mode"
        private const val KEY_SAVED_RING_VOLUME = "saved_ring_volume"
        private const val KEY_SAVED_ALARM_VOLUME = "saved_alarm_volume"
        private const val KEY_SAVED_INTERRUPTION_FILTER = "saved_interruption_filter"

        private const val JSON_ID = "id"
        private const val JSON_NAME = "name"
        private const val JSON_NUMBER = "number"

        @Volatile
        private var instance: PreferencesManager? = null

        fun getInstance(context: Context): PreferencesManager {
            return instance ?: synchronized(this) {
                instance ?: PreferencesManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
