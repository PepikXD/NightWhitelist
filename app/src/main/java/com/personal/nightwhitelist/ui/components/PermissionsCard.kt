package com.personal.nightwhitelist.ui.components

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.nightwhitelist.ui.theme.ActiveGreenDark
import com.personal.nightwhitelist.ui.theme.ActiveGreenLight
import com.personal.nightwhitelist.ui.theme.WarningAmberContainerDark
import com.personal.nightwhitelist.ui.theme.WarningAmberContainerLight
import com.personal.nightwhitelist.ui.theme.WarningAmberDark
import com.personal.nightwhitelist.ui.theme.WarningAmberLight
import com.personal.nightwhitelist.util.PermissionStatus

@Composable
fun PermissionsCard(
    permissionStatus: PermissionStatus,
    onRequestPhoneAndNotificationPermissions: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRequestBatteryOptimization: () -> Unit,
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!permissionStatus.shouldShowChecklist) {
        return
    }

    val isDark = isSystemInDarkTheme()
    val hasCriticalGap = !permissionStatus.hasAllCriticalPermissions

    val containerColor = if (hasCriticalGap) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        if (isDark) WarningAmberContainerDark else WarningAmberContainerLight
    }
    val contentColor = if (hasCriticalGap) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        if (isDark) WarningAmberDark else WarningAmberLight
    }
    val grantedColor = if (isDark) ActiveGreenDark else ActiveGreenLight

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (hasCriticalGap) {
                        Icons.Outlined.ErrorOutline
                    } else {
                        Icons.Outlined.BatteryAlert
                    },
                    contentDescription = null,
                    tint = contentColor
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasCriticalGap) "Required Permissions Missing" else "Recommended Setup",
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "NightWhitelist needs these permissions to detect incoming numbers and switch out of Vibrate mode overnight.",
                style = MaterialTheme.typography.bodyMedium,
                color = contentColor.copy(alpha = 0.9f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            PermissionItemRow(
                title = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    "Phone, Call Log & Notifications"
                } else {
                    "Phone & Call Log Access"
                },
                description = "Reads incoming caller numbers during ringing broadcasts.",
                isGranted = permissionStatus.hasCoreRuntimePermissions,
                actionLabel = "Grant",
                contentColor = contentColor,
                grantedColor = grantedColor,
                onAction = onRequestPhoneAndNotificationPermissions
            )

            if (!permissionStatus.hasCoreRuntimePermissions &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sideloaded APK? If Call Log is blocked, tap App Info → ⋮ → Allow restricted settings.",
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.85f),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onOpenAppInfo,
                        colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
                    ) {
                        Text("App Info")
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = contentColor.copy(alpha = 0.2f)
            )

            PermissionItemRow(
                title = "Do Not Disturb / Ringer Policy",
                description = "Allows switching the phone from Vibrate/DND to Normal and back.",
                isGranted = permissionStatus.hasNotificationPolicyAccess,
                actionLabel = "Open Settings",
                contentColor = contentColor,
                grantedColor = grantedColor,
                onAction = onOpenDndSettings
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                color = contentColor.copy(alpha = 0.2f)
            )

            PermissionItemRow(
                title = "Unrestricted Battery Usage",
                description = "Prevents the OS from throttling the receiver or fallback service overnight.",
                isGranted = permissionStatus.isIgnoringBatteryOptimizations,
                actionLabel = "Allow",
                contentColor = contentColor,
                grantedColor = grantedColor,
                isOptional = true,
                onAction = onRequestBatteryOptimization
            )
        }
    }
}

@Composable
private fun PermissionItemRow(
    title: String,
    description: String,
    isGranted: Boolean,
    actionLabel: String,
    contentColor: Color,
    grantedColor: Color,
    isOptional: Boolean = false,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isGranted) {
                    Icons.Outlined.CheckCircle
                } else {
                    Icons.Outlined.WarningAmber
                },
                contentDescription = null,
                tint = if (isGranted) grantedColor else contentColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = contentColor
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor.copy(alpha = 0.85f)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        if (isGranted) {
            Text(
                text = "Granted",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = grantedColor
            )
        } else if (isOptional) {
            OutlinedButton(
                onClick = onAction,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor)
            ) {
                Text(actionLabel)
            }
        } else {
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(
                    containerColor = contentColor,
                    contentColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Text(actionLabel)
            }
        }
    }
}
