package com.example.scheduledsms.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scheduledsms.alarm.ScheduleManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val scheduleManager = remember { ScheduleManager(context) }
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(context.applicationContext, scheduleManager)
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refresh() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { viewModel.refresh() }

    // Refresh permissions when the screen resumes
    LaunchedEffect(Unit) { viewModel.refresh() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Permissions", style = MaterialTheme.typography.titleMedium)

            // SMS Permission
            PermissionCard(
                title = "Send SMS",
                description = "Required to send scheduled text messages automatically.",
                granted = state.smsPermissionGranted,
                onGrant = {
                    smsPermissionLauncher.launch(android.Manifest.permission.SEND_SMS)
                }
            )

            // Notification Permission (Android 13+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                PermissionCard(
                    title = "Notifications",
                    description = "Used to notify you of send results (optional but recommended).",
                    granted = state.notificationPermissionGranted,
                    onGrant = {
                        notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                )
            }

            Spacer(Modifier.height(8.dp))
            Text("Alarm Access", style = MaterialTheme.typography.titleMedium)

            // Exact Alarm Permission (Android 12+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (state.canScheduleExactAlarms)
                            MaterialTheme.colorScheme.secondaryContainer
                        else
                            MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (state.canScheduleExactAlarms) Icons.Filled.Alarm else Icons.Filled.AlarmOff,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Exact Alarms", style = MaterialTheme.typography.titleSmall)
                        }
                        Text(
                            if (state.canScheduleExactAlarms)
                                "Exact alarm access granted. Messages will be sent at precise times."
                            else
                                "Exact alarm access not granted. Messages may be delayed. Tap below to grant access in Settings > Special app access > Alarms & reminders.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!state.canScheduleExactAlarms) {
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        context.startActivity(
                                            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                        )
                                    }
                                }
                            ) { Text("Open Settings") }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("Battery Optimization", style = MaterialTheme.typography.titleMedium)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (state.batteryOptimizationExempt) Icons.Filled.BatteryFull else Icons.Filled.BatterySaver,
                            contentDescription = null,
                            tint = if (state.batteryOptimizationExempt)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Battery Optimization", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        if (state.batteryOptimizationExempt)
                            "This app is exempt from battery optimization. Scheduled messages should fire reliably."
                        else
                            "Battery optimization is active. On some devices and manufacturers (Samsung, Xiaomi, Huawei, OnePlus), this may delay or prevent scheduled messages. Consider disabling it for this app.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (!state.batteryOptimizationExempt) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(
                                    Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                )
                            }
                        ) { Text("Battery Settings") }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text("About", style = MaterialTheme.typography.titleMedium)

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Scheduled SMS", style = MaterialTheme.typography.titleSmall)
                    Text("Version ${state.appVersion}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("A personal sideloaded SMS scheduler.\nNo data is uploaded or shared.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (granted)
                MaterialTheme.colorScheme.secondaryContainer
            else
                MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = null,
                tint = if (granted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!granted) {
                Spacer(Modifier.width(8.dp))
                Button(onClick = onGrant) { Text("Grant") }
            }
        }
    }
}
