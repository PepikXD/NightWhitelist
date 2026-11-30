package com.personal.nightwhitelist.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.personal.nightwhitelist.MainActivity
import com.personal.nightwhitelist.R

/**
 * Foreground mediaPlayback service that guarantees the fallback alarm-stream ringtone keeps
 * playing while the screen is off or the device is idle until the call is answered or ends.
 */
class FallbackRingerService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_AND_RESTORE) {
            RingerController.stopAndRestoreIfNeeded(applicationContext)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureNotificationChannel()

        val callerName = intent?.getStringExtra(EXTRA_CALLER_NAME).orEmpty()
        val volumePercent = intent?.getIntExtra(EXTRA_VOLUME_PERCENT, 85) ?: 85
        val streamAdjusted = intent?.getBooleanExtra(EXTRA_STREAM_ADJUSTED, true) ?: true

        val notification = buildNotification(callerName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        RingerController.startMediaPlayerInternal(
            context = applicationContext,
            volumePercent = volumePercent,
            useAlarmStream = true,
            streamVolumeAdjusted = streamAdjusted
        )

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        RingerController.stopFallbackPlayerOnly()
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) {
            return
        }
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_description)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(callerName: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FallbackRingerService::class.java).apply {
            action = ACTION_STOP_AND_RESTORE
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val contentText = if (callerName.isNotBlank()) {
            "Ringing loudly for $callerName"
        } else {
            "Ringing loudly for whitelisted caller"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_ring)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(contentText)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                R.drawable.ic_notification_ring,
                getString(R.string.notification_action_stop),
                stopPendingIntent
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "night_whitelist_ring_channel"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_STOP_AND_RESTORE =
            "com.personal.nightwhitelist.action.STOP_AND_RESTORE"
        private const val EXTRA_CALLER_NAME = "extra_caller_name"
        private const val EXTRA_VOLUME_PERCENT = "extra_volume_percent"
        private const val EXTRA_STREAM_ADJUSTED = "extra_stream_adjusted"

        fun start(
            context: Context,
            callerName: String,
            volumePercent: Int,
            streamVolumeAdjusted: Boolean
        ) {
            val intent = Intent(context, FallbackRingerService::class.java).apply {
                putExtra(EXTRA_CALLER_NAME, callerName)
                putExtra(EXTRA_VOLUME_PERCENT, volumePercent)
                putExtra(EXTRA_STREAM_ADJUSTED, streamVolumeAdjusted)
            }
            ContextCompat.startForegroundService(context, intent)
        }
    }
}
