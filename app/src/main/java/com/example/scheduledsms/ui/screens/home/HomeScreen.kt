package com.example.scheduledsms.ui.screens.home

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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scheduledsms.ScheduledSmsApp
import com.example.scheduledsms.alarm.ScheduleManager
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.ScheduledMessage
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onCreateNew: () -> Unit,
    onItemClick: (Long) -> Unit,
    onEditClick: (Long) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ScheduledSmsApp
    val scheduleManager = remember { ScheduleManager(context) }
    val viewModel: HomeViewModel = viewModel(
        factory = HomeViewModel.Factory(app.repository, scheduleManager)
    )
    val schedules by viewModel.schedules.collectAsState()
    var deleteTarget by remember { mutableStateOf<ScheduledMessage?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scheduled Messages") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateNew,
                icon = { Icon(Icons.Filled.Add, contentDescription = "Create") },
                text = { Text("New Schedule") }
            )
        }
    ) { padding ->
        if (schedules.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "No scheduled messages yet",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tap + to create one",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(schedules, key = { it.id }) { message ->
                    ScheduleCard(
                        message = message,
                        onCardClick = { onItemClick(message.id) },
                        onEditClick = { onEditClick(message.id) },
                        onToggleEnabled = { viewModel.toggleEnabled(message) },
                        onDeleteClick = { deleteTarget = message }
                    )
                }
                item { Spacer(modifier = Modifier.height(80.dp)) }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Schedule?") },
            text = { Text("This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target)
                    deleteTarget = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleCard(
    message: ScheduledMessage,
    onCardClick: () -> Unit,
    onEditClick: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        onClick = onCardClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (message.enabled)
                MaterialTheme.colorScheme.surface
            else
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Filled.Sms,
                    contentDescription = null,
                    tint = if (message.enabled)
                        MaterialTheme.colorScheme.primary
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = maskRecipient(message.recipient),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = message.messageBody,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit")
                    }
                    IconButton(onClick = onDeleteClick) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(message)
                message.nextRunAt?.let { nextRun ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                "Next: ${formatDateTime(nextRun)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Schedule, null, Modifier.size(16.dp))
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = RecurrenceCalculator.describe(message.recurrenceConfig, message.scheduledTime),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Switch(
                    checked = message.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    modifier = Modifier.height(24.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusChip(message: ScheduledMessage) {
    val (label, color) = when (message.status) {
        MessageStatus.PENDING -> "Pending" to MaterialTheme.colorScheme.tertiary
        MessageStatus.SENT -> "Sent" to MaterialTheme.colorScheme.primary
        MessageStatus.FAILED -> "Failed" to MaterialTheme.colorScheme.error
        MessageStatus.MISSED -> "Missed" to MaterialTheme.colorScheme.error
        MessageStatus.PAUSED -> "Paused" to MaterialTheme.colorScheme.secondary
        MessageStatus.CANCELLED -> "Cancelled" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    SuggestionChip(
        onClick = {},
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        colors = SuggestionChipDefaults.suggestionChipColors(
            labelColor = color
        )
    )
}

private fun maskRecipient(recipient: String): String {
    val cleaned = recipient.replace(Regex("[\\s\\-]"), "")
    return if (cleaned.length > 4) "***${cleaned.takeLast(4)}" else recipient
}

private fun formatDateTime(epochMillis: Long): String {
    val sdf = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
    return sdf.format(Date(epochMillis))
}
