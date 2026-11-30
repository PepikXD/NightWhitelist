package com.personal.nightwhitelist.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personal.nightwhitelist.util.TimeWindowHelper
import java.time.LocalTime
import kotlin.math.roundToInt

private enum class ActiveTimePicker {
    NONE,
    START,
    END
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleCard(
    startHour: Int,
    startMinute: Int,
    endHour: Int,
    endMinute: Int,
    useFallbackRinger: Boolean,
    fallbackVolumePercent: Int,
    onStartTimeChanged: (Int, Int) -> Unit,
    onEndTimeChanged: (Int, Int) -> Unit,
    onToggleFallbackRinger: (Boolean) -> Unit,
    onFallbackVolumeChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var activePicker by remember { mutableStateOf(ActiveTimePicker.NONE) }
    var sliderValue by remember(fallbackVolumePercent) {
        mutableFloatStateOf(fallbackVolumePercent.toFloat())
    }

    LaunchedEffect(fallbackVolumePercent) {
        sliderValue = fallbackVolumePercent.toFloat()
    }

    val startLocalTime = LocalTime.of(startHour.coerceIn(0, 23), startMinute.coerceIn(0, 59))
    val endLocalTime = LocalTime.of(endHour.coerceIn(0, 23), endMinute.coerceIn(0, 59))
    val windowLabel = when {
        startLocalTime == endLocalTime -> "Always active (24-hour window)"
        TimeWindowHelper.isOvernightWindow(startLocalTime, endLocalTime) ->
            "Overnight schedule (crosses midnight)"
        else -> "Same-day schedule"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Night Schedule & Ringer",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimeSelectButton(
                    label = "Start Time",
                    timeText = TimeWindowHelper.formatTime(startHour, startMinute),
                    onClick = { activePicker = ActiveTimePicker.START },
                    modifier = Modifier.weight(1f)
                )
                TimeSelectButton(
                    label = "End Time",
                    timeText = TimeWindowHelper.formatTime(endHour, endMinute),
                    onClick = { activePicker = ActiveTimePicker.END },
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Text(
                    text = windowLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Use Alarm-Stream Fallback Ringer",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Plays your ringtone on the alarm stream in case your phone ignores mid-call unmuting.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = useFallbackRinger,
                    onCheckedChange = onToggleFallbackRinger
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = if (useFallbackRinger) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Fallback Ringer Volume",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    text = "${sliderValue.roundToInt()}%",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    onFallbackVolumeChanged(sliderValue.roundToInt())
                },
                valueRange = 10f..100f,
                steps = 17,
                enabled = useFallbackRinger
            )
        }
    }

    if (activePicker != ActiveTimePicker.NONE) {
        val isStart = activePicker == ActiveTimePicker.START
        val timePickerState = rememberTimePickerState(
            initialHour = if (isStart) startHour else endHour,
            initialMinute = if (isStart) startMinute else endMinute,
            is24Hour = true
        )
        var useKeyboardInput by remember(activePicker) { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { activePicker = ActiveTimePicker.NONE },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(if (isStart) "Select Start Time" else "Select End Time")
                    IconButton(onClick = { useKeyboardInput = !useKeyboardInput }) {
                        Icon(
                            imageVector = if (useKeyboardInput) {
                                Icons.Outlined.AccessTime
                            } else {
                                Icons.Outlined.Keyboard
                            },
                            contentDescription = "Toggle clock or keyboard input"
                        )
                    }
                }
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    if (useKeyboardInput) {
                        TimeInput(state = timePickerState)
                    } else {
                        TimePicker(state = timePickerState)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isStart) {
                            onStartTimeChanged(timePickerState.hour, timePickerState.minute)
                        } else {
                            onEndTimeChanged(timePickerState.hour, timePickerState.minute)
                        }
                        activePicker = ActiveTimePicker.NONE
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { activePicker = ActiveTimePicker.NONE }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun TimeSelectButton(
    label: String,
    timeText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
