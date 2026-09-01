package com.example.scheduledsms.ui.screens.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.scheduledsms.alarm.ScheduleManager
import com.example.scheduledsms.data.repository.ScheduledMessageRepository
import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduledMessage
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

data class CreateEditUiState(
    val recipient: String = "",
    val messageBody: String = "",
    val scheduleType: ScheduleType = ScheduleType.ONE_TIME,
    val scheduledDate: LocalDate = LocalDate.now().plusDays(1),
    val scheduledTime: LocalTime = LocalTime.of(9, 0),
    val recurrenceType: RecurrenceDisplayType = RecurrenceDisplayType.DAILY,
    val weeklyDays: Set<DayOfWeek> = setOf(DayOfWeek.MONDAY),
    val monthlyDay: Int = 1,
    val recipientError: String? = null,
    val messageError: String? = null,
    val dateError: String? = null,
    val isSaving: Boolean = false,
    val savedId: Long? = null
)

enum class RecurrenceDisplayType {
    DAILY, WEEKDAYS, WEEKLY, MONTHLY
}

class CreateEditViewModel(
    private val repository: ScheduledMessageRepository,
    private val scheduleManager: ScheduleManager,
    private val existingId: Long? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(CreateEditUiState())
    val uiState: StateFlow<CreateEditUiState> = _uiState.asStateFlow()

    init {
        if (existingId != null) {
            loadExisting(existingId)
        }
    }

    private fun loadExisting(id: Long) {
        viewModelScope.launch {
            val message = repository.getScheduleById(id) ?: return@launch
            val (recType, weekDays, monthDay) = when (val rc = message.recurrenceConfig) {
                is RecurrenceConfig.None -> Triple(RecurrenceDisplayType.DAILY, setOf(DayOfWeek.MONDAY), 1)
                is RecurrenceConfig.Daily -> Triple(RecurrenceDisplayType.DAILY, setOf(DayOfWeek.MONDAY), 1)
                is RecurrenceConfig.Weekdays -> Triple(RecurrenceDisplayType.WEEKDAYS, setOf(DayOfWeek.MONDAY), 1)
                is RecurrenceConfig.Weekly -> Triple(RecurrenceDisplayType.WEEKLY, rc.days, 1)
                is RecurrenceConfig.Monthly -> Triple(RecurrenceDisplayType.MONTHLY, setOf(DayOfWeek.MONDAY), rc.dayOfMonth)
            }
            _uiState.update {
                it.copy(
                    recipient = message.recipient,
                    messageBody = message.messageBody,
                    scheduleType = message.scheduleType,
                    scheduledDate = message.scheduledDate,
                    scheduledTime = message.scheduledTime,
                    recurrenceType = recType,
                    weeklyDays = weekDays,
                    monthlyDay = monthDay
                )
            }
        }
    }

    fun onRecipientChanged(value: String) = _uiState.update { it.copy(recipient = value, recipientError = null) }
    fun onMessageBodyChanged(value: String) = _uiState.update { it.copy(messageBody = value, messageError = null) }
    fun onScheduleTypeChanged(type: ScheduleType) = _uiState.update { it.copy(scheduleType = type) }
    fun onDateChanged(date: LocalDate) = _uiState.update { it.copy(scheduledDate = date, dateError = null) }
    fun onTimeChanged(time: LocalTime) = _uiState.update { it.copy(scheduledTime = time) }
    fun onRecurrenceTypeChanged(type: RecurrenceDisplayType) = _uiState.update { it.copy(recurrenceType = type) }
    fun onWeeklyDaysChanged(days: Set<DayOfWeek>) = _uiState.update { it.copy(weeklyDays = days) }
    fun onMonthlyDayChanged(day: Int) = _uiState.update { it.copy(monthlyDay = day) }

    fun save() {
        val state = _uiState.value
        if (!validate(state)) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }

            val recurrenceConfig = when {
                state.scheduleType == ScheduleType.ONE_TIME -> RecurrenceConfig.None
                state.recurrenceType == RecurrenceDisplayType.DAILY -> RecurrenceConfig.Daily
                state.recurrenceType == RecurrenceDisplayType.WEEKDAYS -> RecurrenceConfig.Weekdays
                state.recurrenceType == RecurrenceDisplayType.WEEKLY -> RecurrenceConfig.Weekly(state.weeklyDays)
                state.recurrenceType == RecurrenceDisplayType.MONTHLY -> RecurrenceConfig.Monthly(state.monthlyDay)
                else -> RecurrenceConfig.None
            }

            val now = System.currentTimeMillis()
            val draft = ScheduledMessage(
                id = existingId ?: 0L,
                recipient = state.recipient.trim(),
                messageBody = state.messageBody.trim(),
                scheduleType = state.scheduleType,
                scheduledDate = state.scheduledDate,
                scheduledTime = state.scheduledTime,
                recurrenceConfig = recurrenceConfig,
                enabled = true,
                createdAt = now,
                updatedAt = now,
                status = MessageStatus.PENDING
            )

            val nextRunAt = RecurrenceCalculator.nextRunAt(draft)
            val message = draft.copy(nextRunAt = nextRunAt)

            // Cancel old alarm if editing
            if (existingId != null) {
                scheduleManager.cancel(existingId)
            }

            val savedId = repository.saveSchedule(message)

            // Schedule the alarm
            if (nextRunAt != null) {
                scheduleManager.schedule(message.copy(id = savedId))
            }

            _uiState.update { it.copy(isSaving = false, savedId = savedId) }
        }
    }

    private fun validate(state: CreateEditUiState): Boolean {
        var valid = true

        if (state.recipient.isBlank()) {
            _uiState.update { it.copy(recipientError = "Recipient is required") }
            valid = false
        } else if (!isPlausiblePhoneNumber(state.recipient.trim())) {
            _uiState.update { it.copy(recipientError = "Enter a valid phone number (e.g. +15551234567)") }
            valid = false
        }

        if (state.messageBody.isBlank()) {
            _uiState.update { it.copy(messageError = "Message cannot be empty") }
            valid = false
        }

        if (state.scheduleType == ScheduleType.ONE_TIME) {
            val scheduled = java.time.LocalDateTime.of(state.scheduledDate, state.scheduledTime)
            if (!scheduled.isAfter(java.time.LocalDateTime.now())) {
                _uiState.update { it.copy(dateError = "Scheduled time must be in the future") }
                valid = false
            }
        }

        return valid
    }

    private fun isPlausiblePhoneNumber(number: String): Boolean {
        val stripped = number.replace(Regex("[\\s\\-().+]"), "")
        return stripped.length in 7..15 && stripped.all { it.isDigit() || (it == '+' && stripped.indexOf(it) == 0) }
    }

    class Factory(
        private val repository: ScheduledMessageRepository,
        private val scheduleManager: ScheduleManager,
        private val existingId: Long? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CreateEditViewModel(repository, scheduleManager, existingId) as T
    }
}
