package com.personal.nightwhitelist.ui

import android.Manifest
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personal.nightwhitelist.audio.RingerController
import com.personal.nightwhitelist.data.PreferencesManager
import com.personal.nightwhitelist.ui.components.DebugTestCard
import com.personal.nightwhitelist.ui.components.PermissionsCard
import com.personal.nightwhitelist.ui.components.ScheduleCard
import com.personal.nightwhitelist.ui.components.StatusCard
import com.personal.nightwhitelist.ui.components.WhitelistedContactsCard
import com.personal.nightwhitelist.util.ContactResolverHelper
import com.personal.nightwhitelist.util.PermissionHelper
import com.personal.nightwhitelist.util.ResolvedContact
import com.personal.nightwhitelist.util.TimeWindowHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NightWhitelistScreen() {
    val context = LocalContext.current
    val prefs = remember(context) { PreferencesManager.getInstance(context) }

    val settings by prefs.settingsFlow.collectAsStateWithLifecycle()
    val wasOverridden by prefs.wasOverriddenFlow.collectAsStateWithLifecycle()
    val isTestRinging by RingerController.isTestRinging.collectAsStateWithLifecycle()

    var permissionStatus by remember {
        mutableStateOf(PermissionHelper.checkPermissions(context))
    }
    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    var currentRingerMode by remember {
        mutableIntStateOf(readCurrentRingerMode(context))
    }
    var pendingMultiNumberContact by remember { mutableStateOf<ResolvedContact?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    fun refreshDeviceState() {
        permissionStatus = PermissionHelper.checkPermissions(context)
        currentTime = LocalTime.now()
        currentRingerMode = readCurrentRingerMode(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refreshDeviceState()
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            refreshDeviceState()
        }
    }

    LaunchedEffect(isTestRinging, wasOverridden) {
        currentRingerMode = readCurrentRingerMode(context)
    }

    val requestPhonePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        val updated = PermissionHelper.checkPermissions(context)
        permissionStatus = updated
        if (!updated.hasCoreRuntimePermissions) {
            coroutineScope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = "Permission denied. If restricted for sideloaded APKs, enable it in App Info.",
                    actionLabel = "App Info",
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    PermissionHelper.openAppDetailsSettings(context)
                }
            }
        }
    }

    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri == null) {
            return@rememberLauncherForActivityResult
        }
        val resolved = ContactResolverHelper.resolveContactUri(context, uri)
        if (resolved == null || resolved.numbers.isEmpty()) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Selected contact has no phone numbers.")
            }
            return@rememberLauncherForActivityResult
        }
        if (resolved.numbers.size == 1) {
            val number = resolved.numbers.first()
            val added = prefs.addContact(context, resolved.name, number)
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    if (added) {
                        "Added ${resolved.name.ifBlank { number }} to whitelist."
                    } else {
                        "$number is already whitelisted."
                    }
                )
            }
        } else {
            pendingMultiNumberContact = resolved
        }
    }

    val requestContactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionStatus = PermissionHelper.checkPermissions(context)
        if (granted) {
            pickContactLauncher.launch(null)
        } else {
            coroutineScope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = "Contacts permission is needed to pick a contact.",
                    actionLabel = "App Info",
                    duration = SnackbarDuration.Long
                )
                if (result == SnackbarResult.ActionPerformed) {
                    PermissionHelper.openAppDetailsSettings(context)
                }
            }
        }
    }

    val isWithinWindow = TimeWindowHelper.isWithinWindow(
        now = currentTime,
        start = settings.startTime,
        end = settings.endTime
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "NightWhitelist",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Selective Night-Time Ringer",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StatusCard(
                isMasterEnabled = settings.isMasterEnabled,
                isWithinWindow = isWithinWindow,
                hasCriticalPermissions = permissionStatus.hasAllCriticalPermissions,
                startTimeText = TimeWindowHelper.formatTime(settings.startTime),
                endTimeText = TimeWindowHelper.formatTime(settings.endTime),
                whitelistedCount = settings.whitelistedContacts.size,
                wasOverridden = wasOverridden,
                onToggleMaster = { enabled -> prefs.setMasterEnabled(enabled) },
                onRestoreNow = {
                    RingerController.stopAndRestoreIfNeeded(context)
                    refreshDeviceState()
                }
            )

            if (permissionStatus.shouldShowChecklist) {
                PermissionsCard(
                    permissionStatus = permissionStatus,
                    onRequestPhoneAndNotificationPermissions = {
                        requestPhonePermissionsLauncher.launch(
                            PermissionHelper.requiredCallAndNotificationPermissions()
                        )
                    },
                    onOpenDndSettings = {
                        PermissionHelper.openNotificationPolicySettings(context)
                    },
                    onRequestBatteryOptimization = {
                        PermissionHelper.requestIgnoreBatteryOptimizations(context)
                    },
                    onOpenAppInfo = {
                        PermissionHelper.openAppDetailsSettings(context)
                    }
                )
            }

            ScheduleCard(
                startHour = settings.startHour,
                startMinute = settings.startMinute,
                endHour = settings.endHour,
                endMinute = settings.endMinute,
                useFallbackRinger = settings.useFallbackRinger,
                fallbackVolumePercent = settings.fallbackVolumePercent,
                onStartTimeChanged = { hour, minute ->
                    prefs.setStartTime(hour, minute)
                    currentTime = LocalTime.now()
                },
                onEndTimeChanged = { hour, minute ->
                    prefs.setEndTime(hour, minute)
                    currentTime = LocalTime.now()
                },
                onToggleFallbackRinger = { enabled ->
                    prefs.setUseFallbackRinger(enabled)
                },
                onFallbackVolumeChanged = { percent ->
                    prefs.setFallbackVolumePercent(percent)
                }
            )

            WhitelistedContactsCard(
                contacts = settings.whitelistedContacts,
                onPickFromContacts = {
                    if (permissionStatus.hasReadContacts) {
                        pickContactLauncher.launch(null)
                    } else {
                        requestContactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    }
                },
                onAddManual = { name, phoneNumber ->
                    prefs.addContact(context, name, phoneNumber)
                },
                onRemoveContact = { contactId ->
                    prefs.removeContact(contactId)
                }
            )

            DebugTestCard(
                currentRingerMode = currentRingerMode,
                isTestRinging = isTestRinging,
                useFallbackRinger = settings.useFallbackRinger,
                hasNotificationPolicyAccess = permissionStatus.hasNotificationPolicyAccess,
                onStartTestRinger = {
                    RingerController.startTestRinger(context, 3_000L)
                    currentRingerMode = readCurrentRingerMode(context)
                },
                onStopTestRinger = {
                    RingerController.stopAndRestoreIfNeeded(context)
                    currentRingerMode = readCurrentRingerMode(context)
                }
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    pendingMultiNumberContact?.let { resolved ->
        MultiNumberSelectionDialog(
            contact = resolved,
            onDismiss = { pendingMultiNumberContact = null },
            onSelectNumber = { selectedNumber ->
                val added = prefs.addContact(context, resolved.name, selectedNumber)
                pendingMultiNumberContact = null
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(
                        if (added) {
                            "Added ${resolved.name.ifBlank { selectedNumber }} ($selectedNumber)."
                        } else {
                            "$selectedNumber is already whitelisted."
                        }
                    )
                }
            }
        )
    }
}

@Composable
private fun MultiNumberSelectionDialog(
    contact: ResolvedContact,
    onDismiss: () -> Unit,
    onSelectNumber: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (contact.name.isNotBlank()) {
                    "Choose Number for ${contact.name}"
                } else {
                    "Choose Phone Number"
                }
            )
        },
        text = {
            Column {
                contact.numbers.forEachIndexed { index, number ->
                    if (index > 0) {
                        HorizontalDivider()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectNumber(number) }
                            .padding(vertical = 12.dp, horizontal = 4.dp)
                    ) {
                        Text(
                            text = number,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun readCurrentRingerMode(context: Context): Int {
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    return audioManager?.ringerMode ?: AudioManager.RINGER_MODE_VIBRATE
}
