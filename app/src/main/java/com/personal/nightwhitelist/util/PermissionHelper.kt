package com.personal.nightwhitelist.util

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Snapshot of all runtime and special system permissions required by NightWhitelist.
 */
data class PermissionStatus(
    val hasReadPhoneState: Boolean,
    val hasReadCallLog: Boolean,
    val hasReadContacts: Boolean,
    val hasPostNotifications: Boolean,
    val hasNotificationPolicyAccess: Boolean,
    val isIgnoringBatteryOptimizations: Boolean
) {
    val hasPhoneAndCallLog: Boolean
        get() = hasReadPhoneState && hasReadCallLog

    val hasCoreRuntimePermissions: Boolean
        get() = hasPhoneAndCallLog && hasPostNotifications

    val hasAllCriticalPermissions: Boolean
        get() = hasCoreRuntimePermissions && hasNotificationPolicyAccess

    val shouldShowChecklist: Boolean
        get() = !hasCoreRuntimePermissions ||
            !hasNotificationPolicyAccess ||
            !isIgnoringBatteryOptimizations
}

/**
 * Checks runtime/special permissions and launches system settings intents safely.
 */
object PermissionHelper {

    fun checkPermissions(context: Context): PermissionStatus {
        val readPhoneState = isGranted(context, Manifest.permission.READ_PHONE_STATE)
        val readCallLog = isGranted(context, Manifest.permission.READ_CALL_LOG)
        val readContacts = isGranted(context, Manifest.permission.READ_CONTACTS)
        val postNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(context, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val hasDndAccess = notificationManager?.isNotificationPolicyAccessGranted == true

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val ignoringBattery = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true

        return PermissionStatus(
            hasReadPhoneState = readPhoneState,
            hasReadCallLog = readCallLog,
            hasReadContacts = readContacts,
            hasPostNotifications = postNotifications,
            hasNotificationPolicyAccess = hasDndAccess,
            isIgnoringBatteryOptimizations = ignoringBattery
        )
    }

    /**
     * Returns the runtime permissions needed for call interception and foreground notifications.
     */
    fun requiredCallAndNotificationPermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.READ_CALL_LOG
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        return permissions.toTypedArray()
    }

    fun openNotificationPolicySettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        if (!launchSafely(context, intent)) {
            openAppDetailsSettings(context)
        }
    }

    fun requestIgnoreBatteryOptimizations(context: Context) {
        val directIntent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        if (!launchSafely(context, directIntent)) {
            val listIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            if (!launchSafely(context, listIntent)) {
                openAppDetailsSettings(context)
            }
        }
    }

    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        launchSafely(context, intent)
    }

    private fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun launchSafely(context: Context, intent: Intent): Boolean {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
