package com.example.scheduledsms.ui.screens.details

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scheduledsms.ScheduledSmsApp
import com.example.scheduledsms.alarm.ScheduleManager
import com.example.scheduledsms.domain.model.MessageHistory
import com.example.scheduledsms.domain.model.ScheduledMessage
import com.example.scheduledsms.domain.model.SendResult
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailsScreen(
    scheduleId: Long,
    onEditClick: () -> Unit,
    onNavigateUp: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ScheduledSmsApp
    val scheduleManager = remember { ScheduleManager(context) }
    val viewModel: DetailsViewModel = viewModel(
        factory = DetailsViewModel.Factory(app.repository, scheduleManager, scheduleId)
    )
    val schedule by viewModel.schedule.collectAsState()
    val history by viewModel.history.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var expandedError by remember { mutableStateOf<MessageHistory?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Schedule Details") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Filled.Edit, "Edit")
                    }
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Filled.Delete, "Delete",
                            tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        schedule?.let { msg ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item { MessageDetailsCard(msg, onToggle = viewModel::toggleEnabled) }
                item {
                    Text("History", style = MaterialTheme.typography.titleMedium)
                }
                if (history.isEmpty()) {
                    item {
                        Text("No send history yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    items(history) { entry ->
                        HistoryEntry(entry, onErrorClick = { expandedError = entry })
                    }
                }
            }
        } ?: Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete Schedule?") },
            text = { Text("This will cancel all pending alarms. History will be kept.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete { onNavigateUp() }
                    showDeleteDialog = false
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    expandedError?.let { entry ->
        AlertDialog(
            onDismissRequest = { expandedError = null },
            title = { Text("Error Details") },
            text = { Text(entry.errorMessage ?: "No additional details available.") },
            confirmButton = {
                TextButton(onClick = { expandedError = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MessageDetailsCard(message: ScheduledMessage, onToggle: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Enabled", style = MaterialTheme.typography.labelLarge)
                Switch(checked = message.enabled, onCheckedChange = { onToggle() })
            }
            HorizontalDivider()
            DetailRow(label = "Recipient", value = message.recipient)
            DetailRow(label = "Message", value = message.messageBody)
            DetailRow(label = "Schedule", value = RecurrenceCalculator.describe(message.recurrenceConfig, message.scheduledTime))
            message.nextRunAt?.let { DetailRow(label = "Next Run", value = formatDateTime(it)) }
            message.lastRunAt?.let { DetailRow(label = "Last Run", value = formatDateTime(it)) }
            DetailRow(label = "Status", value = message.status.name)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun HistoryEntry(entry: MessageHistory, onErrorClick: () -> Unit) {
    val isSuccess = entry.result == SendResult.SUCCESS
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isSuccess)
                MaterialTheme.colorScheme.secondaryContainer
            else
                MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSuccess) Icons.Filled.CheckCircle else Icons.Filled.Error,
                contentDescription = null,
                tint = if (isSuccess) MaterialTheme.colorScheme.secondary
                       else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(entry.result.name, style = MaterialTheme.typography.labelMedium)
                Text(formatDateTime(entry.attemptedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!isSuccess && entry.errorMessage != null) {
                TextButton(onClick = onErrorClick) { Text("Details") }
            }
        }
    }
}

private fun formatDateTime(epochMillis: Long): String {
    val sdf = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
    return sdf.format(Date(epochMillis))
}
