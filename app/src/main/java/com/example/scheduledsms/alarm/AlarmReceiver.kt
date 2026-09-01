package com.example.scheduledsms.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.scheduledsms.data.db.AppDatabase
import com.example.scheduledsms.data.repository.ScheduledMessageRepository
import com.example.scheduledsms.domain.model.MessageHistory
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.RecurrenceConfig
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.model.SendResult
import com.example.scheduledsms.domain.model.SmsResult
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import com.example.scheduledsms.service.SmsSender
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "AlarmReceiver"

/**
 * Receives the broadcast when a scheduled alarm fires.
 *
 * This is the core of the scheduling system. It must:
 * 1. Validate the schedule still exists and is enabled.
 * 2. Send the SMS.
 * 3. Record the result in history.
 * 4. Update the schedule status.
 * 5. Schedule the next recurrence if applicable.
 *
 * BroadcastReceivers have a limited execution window on modern Android.
 * We use goAsync() to get a bit more time, but keep work as short as possible.
 * For longer async work we use a coroutine in the application scope.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val scheduleId = intent.getLongExtra(ScheduleManager.EXTRA_SCHEDULE_ID, -1L)
        if (scheduleId == -1L) {
            Log.e(TAG, "Received alarm with no schedule ID")
            return
        }

        Log.d(TAG, "Alarm received for schedule id=$scheduleId")

        val pendingResult = goAsync()
        val scope = CoroutineScope(Dispatchers.IO)

        scope.launch {
            try {
                processAlarm(context, scheduleId)
            } catch (e: Exception) {
                Log.e(TAG, "Unhandled exception in alarm processing: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun processAlarm(context: Context, scheduleId: Long) {
        val db = AppDatabase.getInstance(context)
        val repository = ScheduledMessageRepository(db)
        val scheduleManager = ScheduleManager(context)
        val smsSender = SmsSender(context)

        // 1. Load the schedule
        val message = repository.getScheduleById(scheduleId)
        if (message == null) {
            Log.w(TAG, "Schedule $scheduleId not found (deleted?). Nothing to do.")
            return
        }

        // 2. Verify it is still enabled
        if (!message.enabled) {
            Log.d(TAG, "Schedule $scheduleId is disabled. Skipping.")
            scheduleManager.cancel(scheduleId)
            return
        }

        // 3. Send the SMS
        val now = System.currentTimeMillis()
        val smsResult = smsSender.send(message.recipient, message.messageBody)

        val (sendResult, errorMsg) = when (smsResult) {
            is SmsResult.Success -> Pair(SendResult.SUCCESS, null)
            is SmsResult.Failure -> Pair(SendResult.FAILED, smsResult.reason)
            is SmsResult.PermissionDenied -> Pair(SendResult.PERMISSION_DENIED, "SEND_SMS permission not granted")
            is SmsResult.NoSmsCapability -> Pair(SendResult.NO_SMS_CAPABILITY, "Device has no SMS capability")
        }

        // 4. Record history
        repository.recordHistory(
            MessageHistory(
                scheduledMessageId = scheduleId,
                recipient = message.recipient,
                messageBody = message.messageBody,
                attemptedAt = now,
                result = sendResult,
                errorMessage = errorMsg
            )
        )

        // 5. Update schedule and schedule next run
        when (message.scheduleType) {
            ScheduleType.ONE_TIME -> {
                val newStatus = if (smsResult is SmsResult.Success) MessageStatus.SENT else MessageStatus.FAILED
                repository.updateRunInfo(
                    id = scheduleId,
                    nextRunAt = null,
                    lastRunAt = now,
                    status = newStatus
                )
            }
            ScheduleType.RECURRING -> {
                // Calculate next occurrence strictly after now
                val updatedMessage = message.copy(lastRunAt = now)
                val nextRunAt = RecurrenceCalculator.nextRunAt(updatedMessage, after = now)
                val newStatus = if (smsResult is SmsResult.Success) MessageStatus.SENT else MessageStatus.FAILED

                repository.updateRunInfo(
                    id = scheduleId,
                    nextRunAt = nextRunAt,
                    lastRunAt = now,
                    status = newStatus
                )

                if (nextRunAt != null) {
                    val rescheduled = updatedMessage.copy(nextRunAt = nextRunAt)
                    scheduleManager.schedule(rescheduled)
                    Log.d(TAG, "Rescheduled id=$scheduleId for next run at $nextRunAt")
                } else {
                    Log.d(TAG, "No more runs for id=$scheduleId")
                }
            }
        }
    }
}
