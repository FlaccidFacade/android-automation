package com.example.scheduledsms.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.scheduledsms.data.db.AppDatabase
import com.example.scheduledsms.data.repository.ScheduledMessageRepository
import com.example.scheduledsms.domain.model.MessageHistory
import com.example.scheduledsms.domain.model.MessageStatus
import com.example.scheduledsms.domain.model.ScheduleType
import com.example.scheduledsms.domain.model.SendResult
import com.example.scheduledsms.domain.usecase.RecurrenceCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "BootReceiver"

/**
 * Restores all active scheduled alarms after device reboot.
 *
 * AlarmManager alarms are cleared when the device reboots, so this receiver
 * re-registers them. It also handles messages that were scheduled to fire
 * while the device was powered off.
 *
 * Behavior for missed messages:
 * - ONE_TIME: Marked as MISSED. The old message is NOT sent automatically
 *   because sending an old message unexpectedly after reboot can be surprising.
 *   The user will see it in the history as "missed" and can manually retry.
 * - RECURRING: Calculate the next valid future occurrence and schedule it.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_BOOT_COMPLETED && action != "android.intent.action.LOCKED_BOOT_COMPLETED") {
            return
        }

        Log.d(TAG, "Boot completed. Restoring alarms...")

        val pendingResult = goAsync()
        val scope = CoroutineScope(Dispatchers.IO)

        scope.launch {
            try {
                restoreAlarms(context)
            } catch (e: Exception) {
                Log.e(TAG, "Error restoring alarms after boot: ${e.message}")
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun restoreAlarms(context: Context) {
        val db = AppDatabase.getInstance(context)
        val repository = ScheduledMessageRepository(db)
        val scheduleManager = ScheduleManager(context)
        val now = System.currentTimeMillis()

        val activeSchedules = repository.getAllActiveSchedules()
        Log.d(TAG, "Found ${activeSchedules.size} active schedules to restore")

        for (schedule in activeSchedules) {
            when (schedule.scheduleType) {
                ScheduleType.ONE_TIME -> {
                    val scheduledAt = schedule.nextRunAt
                    if (scheduledAt == null || scheduledAt > now) {
                        // Still in the future, re-register
                        if (scheduledAt != null) {
                            scheduleManager.schedule(schedule)
                            Log.d(TAG, "Re-registered one-time alarm for id=${schedule.id}")
                        }
                    } else {
                        // Missed — the time already passed while device was off
                        Log.w(TAG, "One-time schedule ${schedule.id} was missed (time passed during reboot)")
                        repository.recordHistory(
                            MessageHistory(
                                scheduledMessageId = schedule.id,
                                recipient = schedule.recipient,
                                messageBody = schedule.messageBody,
                                attemptedAt = now,
                                result = SendResult.MISSED,
                                errorMessage = "Device was off when this message was scheduled to send"
                            )
                        )
                        repository.updateRunInfo(
                            id = schedule.id,
                            nextRunAt = null,
                            lastRunAt = now,
                            status = MessageStatus.MISSED
                        )
                    }
                }
                ScheduleType.RECURRING -> {
                    // Calculate the next valid future run
                    val nextRunAt = RecurrenceCalculator.nextRunAt(schedule, after = now)
                    if (nextRunAt != null) {
                        val updated = schedule.copy(nextRunAt = nextRunAt)
                        repository.updateRunInfo(
                            id = schedule.id,
                            nextRunAt = nextRunAt,
                            lastRunAt = schedule.lastRunAt,
                            status = MessageStatus.PENDING
                        )
                        scheduleManager.schedule(updated)
                        Log.d(TAG, "Restored recurring alarm for id=${schedule.id} next at $nextRunAt")
                    }
                }
            }
        }
    }
}
