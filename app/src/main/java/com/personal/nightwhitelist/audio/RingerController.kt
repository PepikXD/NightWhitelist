package com.personal.nightwhitelist.audio

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import com.personal.nightwhitelist.data.AppSettings
import com.personal.nightwhitelist.data.PreferencesManager
import com.personal.nightwhitelist.model.WhitelistedContact
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Controls switching the device out of Vibrate/DND for whitelisted calls, driving the optional
 * alarm-stream fallback ringer, and restoring the exact prior ringer mode when the call ends.
 */
object RingerController {

    private const val TAG = "NightWhitelistRinger"
    private const val RING_VOLUME_RATIO = 0.85f

    private val mainHandler = Handler(Looper.getMainLooper())
    private var mediaPlayer: MediaPlayer? = null
    private var testRestoreRunnable: Runnable? = null

    private val _isTestRinging = MutableStateFlow(false)
    val isTestRinging: StateFlow<Boolean> = _isTestRinging.asStateFlow()

    @Synchronized
    fun onWhitelistedCallRinging(
        context: Context,
        contact: WhitelistedContact,
        settings: AppSettings
    ) {
        val appContext = context.applicationContext
        cancelTestTimerOnly()

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val prefs = PreferencesManager.getInstance(appContext)

        captureSnapshotIfNotOverridden(prefs, audioManager, notificationManager)
        applyLoudRingOverride(audioManager, notificationManager)

        if (settings.useFallbackRinger) {
            val alarmAdjusted =
                applyAlarmVolumeOverride(audioManager, settings.fallbackVolumePercent)
            val callerDisplay = contact.name.ifBlank { contact.phoneNumber }
            startFallbackRingerWithInProcessFallback(
                context = appContext,
                callerDisplay = callerDisplay,
                volumePercent = settings.fallbackVolumePercent,
                alarmAdjusted = alarmAdjusted
            )
        }
    }

    /**
     * Simulates a whitelisted call override for [durationMs] milliseconds (default 3 seconds)
     * and automatically restores the previous ringer state afterward.
     */
    @Synchronized
    fun startTestRinger(context: Context, durationMs: Long = 3_000L) {
        val appContext = context.applicationContext
        cancelTestTimerOnly()

        val prefs = PreferencesManager.getInstance(appContext)
        val settings = prefs.getSettings()
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        captureSnapshotIfNotOverridden(prefs, audioManager, notificationManager)
        applyLoudRingOverride(audioManager, notificationManager)

        _isTestRinging.value = true

        if (settings.useFallbackRinger) {
            val alarmAdjusted =
                applyAlarmVolumeOverride(audioManager, settings.fallbackVolumePercent)
            startFallbackRingerWithInProcessFallback(
                context = appContext,
                callerDisplay = "Test Whitelisted Call",
                volumePercent = settings.fallbackVolumePercent,
                alarmAdjusted = alarmAdjusted
            )
        } else {
            // When fallback alarm stream is disabled, play on the ringtone stream so the user
            // can still hear the 3-second verification test without a real incoming call.
            startMediaPlayerInternal(
                context = appContext,
                volumePercent = 85,
                useAlarmStream = false,
                streamVolumeAdjusted = true
            )
        }

        val runnable = Runnable {
            stopAndRestoreIfNeeded(appContext)
        }
        testRestoreRunnable = runnable
        mainHandler.postDelayed(runnable, durationMs)
    }

    @Synchronized
    fun stopAndRestoreIfNeeded(context: Context) {
        val appContext = context.applicationContext
        cancelTestTimerOnly()
        stopFallbackPlayerOnly()

        try {
            appContext.stopService(Intent(appContext, FallbackRingerService::class.java))
        } catch (e: Exception) {
            Log.w(TAG, "Unable to stop FallbackRingerService cleanly", e)
        }

        val prefs = PreferencesManager.getInstance(appContext)
        val snapshot = prefs.getOverrideSnapshot()
        if (!snapshot.wasOverridden) {
            return
        }

        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        if (audioManager != null) {
            if (snapshot.savedAlarmVolume >= 0) {
                try {
                    val maxAlarm = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
                    audioManager.setStreamVolume(
                        AudioManager.STREAM_ALARM,
                        snapshot.savedAlarmVolume.coerceIn(0, maxAlarm),
                        0
                    )
                } catch (e: SecurityException) {
                    Log.w(TAG, "Unable to restore STREAM_ALARM volume", e)
                }
            }

            try {
                when (snapshot.savedRingerMode) {
                    AudioManager.RINGER_MODE_NORMAL -> {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                        if (snapshot.savedRingVolume >= 0) {
                            val maxRing = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
                            audioManager.setStreamVolume(
                                AudioManager.STREAM_RING,
                                snapshot.savedRingVolume.coerceIn(0, maxRing),
                                0
                            )
                        }
                    }

                    AudioManager.RINGER_MODE_VIBRATE -> {
                        // Do not set STREAM_RING to 0 after switching to VIBRATE, as some OEMs
                        // demote VIBRATE to SILENT if STREAM_RING is explicitly written as 0.
                        audioManager.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                    }

                    AudioManager.RINGER_MODE_SILENT -> {
                        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
                    }
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Missing DND permission while restoring ringerMode", e)
            }
        }

        if (notificationManager != null &&
            notificationManager.isNotificationPolicyAccessGranted &&
            snapshot.savedInterruptionFilter > 0 &&
            snapshot.savedInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN &&
            snapshot.savedInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        ) {
            try {
                notificationManager.setInterruptionFilter(snapshot.savedInterruptionFilter)
            } catch (e: SecurityException) {
                Log.w(TAG, "Unable to restore interruption filter", e)
            }
        }

        prefs.clearOverrideSnapshot()
    }

    @Synchronized
    fun startMediaPlayerInternal(
        context: Context,
        volumePercent: Int,
        useAlarmStream: Boolean,
        streamVolumeAdjusted: Boolean
    ) {
        stopFallbackPlayerOnly()

        val appContext = context.applicationContext
        val candidateUris = listOfNotNull(
            RingtoneManager.getActualDefaultRingtoneUri(appContext, RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ).distinct()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(
                if (useAlarmStream) {
                    AudioAttributes.USAGE_ALARM
                } else {
                    AudioAttributes.USAGE_NOTIFICATION_RINGTONE
                }
            )
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val playerGain = if (streamVolumeAdjusted) {
            1.0f
        } else {
            (volumePercent / 100f).coerceIn(0.1f, 1.0f)
        }

        for (uri in candidateUris) {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(audioAttributes)
                player.setWakeMode(appContext, PowerManager.PARTIAL_WAKE_LOCK)
                player.setDataSource(appContext, uri)
                player.isLooping = true
                player.setVolume(playerGain, playerGain)
                player.prepare()
                player.start()
                mediaPlayer = player
                return
            } catch (e: Exception) {
                Log.w(TAG, "Failed to play candidate ringtone URI: $uri", e)
                try {
                    player.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    @Synchronized
    fun stopFallbackPlayerOnly() {
        val player = mediaPlayer ?: return
        mediaPlayer = null
        try {
            if (player.isPlaying) {
                player.stop()
            }
        } catch (_: IllegalStateException) {
        }
        try {
            player.reset()
        } catch (_: IllegalStateException) {
        }
        try {
            player.release()
        } catch (_: Exception) {
        }
    }

    private fun captureSnapshotIfNotOverridden(
        prefs: PreferencesManager,
        audioManager: AudioManager?,
        notificationManager: NotificationManager?
    ) {
        if (prefs.getOverrideSnapshot().wasOverridden) {
            return
        }
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_VIBRATE
        val ringVolume = audioManager?.getStreamVolume(AudioManager.STREAM_RING) ?: -1
        val alarmVolume = audioManager?.getStreamVolume(AudioManager.STREAM_ALARM) ?: -1
        val interruptionFilter = notificationManager?.currentInterruptionFilter ?: -1
        prefs.saveOverrideSnapshot(
            ringerMode = ringerMode,
            ringVolume = ringVolume,
            alarmVolume = alarmVolume,
            interruptionFilter = interruptionFilter
        )
    }

    private fun applyLoudRingOverride(
        audioManager: AudioManager?,
        notificationManager: NotificationManager?
    ) {
        if (notificationManager != null && notificationManager.isNotificationPolicyAccessGranted) {
            val currentFilter = notificationManager.currentInterruptionFilter
            if (currentFilter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                currentFilter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            ) {
                try {
                    notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                } catch (e: SecurityException) {
                    Log.w(TAG, "Failed to clear interruption filter", e)
                }
            }
        }

        if (audioManager != null) {
            try {
                audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
                val maxRing = audioManager.getStreamMaxVolume(AudioManager.STREAM_RING)
                if (maxRing > 0) {
                    val targetRing = (maxRing * RING_VOLUME_RATIO).roundToInt().coerceIn(1, maxRing)
                    audioManager.setStreamVolume(AudioManager.STREAM_RING, targetRing, 0)
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "Missing DND permission to override ringerMode", e)
            }
        }
    }

    private fun applyAlarmVolumeOverride(
        audioManager: AudioManager?,
        volumePercent: Int
    ): Boolean {
        if (audioManager == null) {
            return false
        }
        return try {
            val maxAlarm = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (maxAlarm > 0) {
                val targetAlarm =
                    (maxAlarm * (volumePercent.coerceIn(10, 100) / 100f))
                        .roundToInt()
                        .coerceIn(1, maxAlarm)
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, targetAlarm, 0)
                true
            } else {
                false
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to set STREAM_ALARM volume", e)
            false
        }
    }

    private fun startFallbackRingerWithInProcessFallback(
        context: Context,
        callerDisplay: String,
        volumePercent: Int,
        alarmAdjusted: Boolean
    ) {
        try {
            FallbackRingerService.start(
                context = context,
                callerName = callerDisplay,
                volumePercent = volumePercent,
                streamVolumeAdjusted = alarmAdjusted
            )
        } catch (e: Exception) {
            // On Android 12+ if the user has not disabled battery optimizations yet,
            // ForegroundServiceStartNotAllowedException may be thrown from background receivers.
            Log.w(TAG, "Foreground service start blocked; playing fallback directly in-process", e)
            startMediaPlayerInternal(
                context = context,
                volumePercent = volumePercent,
                useAlarmStream = true,
                streamVolumeAdjusted = alarmAdjusted
            )
        }
    }

    private fun cancelTestTimerOnly() {
        testRestoreRunnable?.let { mainHandler.removeCallbacks(it) }
        testRestoreRunnable = null
        _isTestRinging.value = false
    }
}
