package com.example.scheduledsms.ui.screens.create

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.scheduledsms.ScheduledSmsApp
import com.example.scheduledsms.alarm.ScheduleManager
import com.example.scheduledsms.domain.model.ScheduleType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private const val SMS_CHAR_LIMIT = 160
private const val SMS_MULTIPART_LIMIT = 153

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEditScreen(
    scheduleId: Long? = null,
    onSaved: (Long) -> Unit,
    onNavigateUp: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as ScheduledSmsApp
    val scheduleManager = remember { ScheduleManager(context) }
    val viewModel: CreateEditViewModel = viewModel(
        factory = CreateEditViewModel.Factory(app.repository, scheduleManager, scheduleId)
    )
    val state by viewModel.uiState.collectAsState()

    LaunchedEffect(state.savedId) {
        state.savedId?.let { onSaved(it) }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (scheduleId == null) "New Schedule" else "Edit Schedule") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Recipient
            OutlinedTextField(
                value = state.recipient,
                onValueChange = viewModel::onRecipientChanged,
                label = { Text("Phone Number") },
                placeholder = { Text("+15551234567") },
                leadingIcon = { Icon(Icons.Filled.Phone, null) },
                isError = state.recipientError != null,
                supportingText = state.recipientError?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            // Message body
            val charCount = state.messageBody.length
            val partCount = if (charCount <= SMS_CHAR_LIMIT) 1
                           else (charCount + SMS_MULTIPART_LIMIT - 1) / SMS_MULTIPART_LIMIT
            OutlinedTextField(
                value = state.messageBody,
                onValueChange = viewModel::onMessageBodyChanged,
                label = { Text("Message") },
                isError = state.messageError != null,
                supportingText = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        state.messageError?.let { Text(it) } ?: Text("")
                        val remaining = if (charCount <= SMS_CHAR_LIMIT) SMS_CHAR_LIMIT - charCount
                                        else SMS_MULTIPART_LIMIT - (charCount % SMS_MULTIPART_LIMIT)
                        Text("$remaining chars \u00b7 $partCount SMS",
                            style = MaterialTheme.typography.labelSmall)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                maxLines = 8
            )

            // Schedule type
            Text("Schedule Type", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = state.scheduleType == ScheduleType.ONE_TIME,
                    onClick = { viewModel.onScheduleTypeChanged(ScheduleType.ONE_TIME) },
                    label = { Text("One Time") }
                )
                FilterChip(
                    selected = state.scheduleType == ScheduleType.RECURRING,
                    onClick = { viewModel.onScheduleTypeChanged(ScheduleType.RECURRING) },
                    label = { Text("Recurring") }
                )
            }

            // Date and Time pickers
            if (state.scheduleType == ScheduleType.ONE_TIME) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.DateRange, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(state.scheduledDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy")))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Schedule, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(state.scheduledTime.format(DateTimeFormatter.ofPattern("h:mm a")))
                    }
                }
                state.dateError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall)
                }
            } else {
                // Recurring: always show time, show recurrence type
                OutlinedButton(
                    onClick = { showTimePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Schedule, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Time: ${state.scheduledTime.format(DateTimeFormatter.ofPattern("h:mm a"))}")
                }

                Text("Repeat", style = MaterialTheme.typography.labelLarge)
                RecurrenceSelector(
                    recurrenceType = state.recurrenceType,
                    weeklyDays = state.weeklyDays,
                    monthlyDay = state.monthlyDay,
                    onRecurrenceTypeChanged = viewModel::onRecurrenceTypeChanged,
                    onWeeklyDaysChanged = viewModel::onWeeklyDaysChanged,
                    onMonthlyDayChanged = viewModel::onMonthlyDayChanged
                )
            }

            Button(
                onClick = viewModel::save,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                enabled = !state.isSaving
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text("Save Schedule")
                }
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            date = state.scheduledDate,
            onDismiss = { showDatePicker = false },
            onDateSelected = { date ->
                viewModel.onDateChanged(date)
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        TimePickerDialog(
            time = state.scheduledTime,
            onDismiss = { showTimePicker = false },
            onTimeSelected = { time ->
                viewModel.onTimeChanged(time)
                showTimePicker = false
            }
        )
    }
}

@Composable
private fun RecurrenceSelector(
    recurrenceType: RecurrenceDisplayType,
    weeklyDays: Set<DayOfWeek>,
    monthlyDay: Int,
    onRecurrenceTypeChanged: (RecurrenceDisplayType) -> Unit,
    onWeeklyDaysChanged: (Set<DayOfWeek>) -> Unit,
    onMonthlyDayChanged: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            RecurrenceDisplayType.values().forEach { type ->
                FilterChip(
                    selected = recurrenceType == type,
                    onClick = { onRecurrenceTypeChanged(type) },
                    label = { Text(type.label, style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (recurrenceType == RecurrenceDisplayType.WEEKLY) {
            Text("Days:", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.values().forEach { day ->
                    FilterChip(
                        selected = day in weeklyDays,
                        onClick = {
                            val newDays = if (day in weeklyDays) {
                                weeklyDays - day
                            } else weeklyDays + day
                            if (newDays.isNotEmpty()) onWeeklyDaysChanged(newDays)
                        },
                        label = {
                            Text(
                                day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }

        if (recurrenceType == RecurrenceDisplayType.MONTHLY) {
            Text("Day of month: $monthlyDay", style = MaterialTheme.typography.bodySmall)
            Slider(
                value = monthlyDay.toFloat(),
                onValueChange = { onMonthlyDayChanged(it.toInt().coerceIn(1, 28)) },
                valueRange = 1f..28f,
                steps = 26
            )
            Text("Note: Capped at day 28 to work across all months",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private val RecurrenceDisplayType.label: String get() = when (this) {
    RecurrenceDisplayType.DAILY -> "Daily"
    RecurrenceDisplayType.WEEKDAYS -> "Weekdays"
    RecurrenceDisplayType.WEEKLY -> "Weekly"
    RecurrenceDisplayType.MONTHLY -> "Monthly"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerDialog(
    date: LocalDate,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit
) {
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = date.toEpochDay() * 86_400_000L + java.util.TimeZone.getDefault().rawOffset
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                datePickerState.selectedDateMillis?.let { millis ->
                    val days = (millis - java.util.TimeZone.getDefault().rawOffset) / 86_400_000L
                    onDateSelected(LocalDate.ofEpochDay(days))
                }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    time: LocalTime,
    onDismiss: () -> Unit,
    onTimeSelected: (LocalTime) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = time.hour,
        initialMinute = time.minute,
        is24Hour = false
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Time") },
        text = { TimePicker(state = timePickerState) },
        confirmButton = {
            TextButton(onClick = {
                onTimeSelected(LocalTime.of(timePickerState.hour, timePickerState.minute))
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
