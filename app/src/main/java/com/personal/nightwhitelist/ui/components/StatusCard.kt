package com.personal.nightwhitelist.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.BedtimeOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.nightwhitelist.ui.theme.ActiveGreenContainerDark
import com.personal.nightwhitelist.ui.theme.ActiveGreenContainerLight
import com.personal.nightwhitelist.ui.theme.ActiveGreenDark
import com.personal.nightwhitelist.ui.theme.ActiveGreenLight
import com.personal.nightwhitelist.ui.theme.WarningAmberContainerDark
import com.personal.nightwhitelist.ui.theme.WarningAmberContainerLight
import com.personal.nightwhitelist.ui.theme.WarningAmberDark
import com.personal.nightwhitelist.ui.theme.WarningAmberLight

@Composable
fun StatusCard(
    isMasterEnabled: Boolean,
    isWithinWindow: Boolean,
    hasCriticalPermissions: Boolean,
    startTimeText: String,
    endTimeText: String,
    whitelistedCount: Int,
    wasOverridden: Boolean,
    onToggleMaster: (Boolean) -> Unit,
    onRestoreNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val isActivelyGuarding = isMasterEnabled && isWithinWindow && hasCriticalPermissions

    val badgeContainerColor = when {
        !isMasterEnabled -> MaterialTheme.colorScheme.surfaceVariant
        !hasCriticalPermissions -> MaterialTheme.colorScheme.errorContainer
        isWithinWindow -> if (isDark) ActiveGreenContainerDark else ActiveGreenContainerLight
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContentColor = when {
        !isMasterEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
        !hasCriticalPermissions -> MaterialTheme.colorScheme.onErrorContainer
        isWithinWindow -> if (isDark) ActiveGreenDark else ActiveGreenLight
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    val badgeIcon = when {
        !isMasterEnabled -> Icons.Outlined.BedtimeOff
        !hasCriticalPermissions -> Icons.Outlined.WarningAmber
        isWithinWindow -> Icons.Outlined.NotificationsActive
        else -> Icons.Outlined.Schedule
    }

    val statusTitle = when {
        !isMasterEnabled -> "Protection Paused"
        !hasCriticalPermissions -> "Permissions Required"
        isWithinWindow -> "Night Window Active Now"
        else -> "Scheduled • Standby"
    }

    val statusSubtitle = when {
        !isMasterEnabled -> "Master toggle is off. All incoming calls stay on your system ringer mode."
        !hasCriticalPermissions -> "Grant phone, call log, and Do Not Disturb access below so calls can ring."
        isWithinWindow && whitelistedCount == 0 ->
            "Active until $endTimeText, but your whitelist has no numbers yet."
        isWithinWindow ->
            "Active until $endTimeText • $whitelistedCount whitelisted ${if (whitelistedCount == 1) "number" else "numbers"} will ring loudly."
        else ->
            "Next window $startTimeText – $endTimeText • $whitelistedCount whitelisted ${if (whitelistedCount == 1) "number" else "numbers"}."
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isActivelyGuarding) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceContainer
            }
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isMasterEnabled) Icons.Outlined.Bedtime else Icons.Outlined.BedtimeOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "NightWhitelist",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isMasterEnabled) "Master protection enabled" else "Master protection disabled",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = isMasterEnabled,
                    onCheckedChange = onToggleMaster
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = badgeContainerColor,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = badgeIcon,
                        contentDescription = null,
                        tint = badgeContentColor,
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = badgeContentColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = statusSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = badgeContentColor
                        )
                    }
                }
            }

            if (wasOverridden) {
                Spacer(modifier = Modifier.height(12.dp))
                val overrideBg = if (isDark) WarningAmberContainerDark else WarningAmberContainerLight
                val overrideFg = if (isDark) WarningAmberDark else WarningAmberLight
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = overrideBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ringer Override Active",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = overrideFg
                            )
                            Text(
                                text = "Previous ringer mode will auto-restore when the call ends.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = overrideFg
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onRestoreNow,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = overrideFg.copy(alpha = 0.16f),
                                contentColor = overrideFg
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                }
            }
        }
    }
}
