package com.example.scheduledsms.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.scheduledsms.domain.model.ScheduledMessage

private const val TAG = "ScheduleManager"
private const val ACTION_ALARM = "com.example.scheduledsms.ALARM_FIRE"
private const val EXTRA_SCHEDULE_ID = "schedule_id"

/**
 * Manages AlarmManager entries for scheduled messages.
 *
 * Design notes:
 * - Uses deterministic PendingIntent request codes derived from the schedule ID.
 * - Uses setExactAndAllowWhileIdle for reliable delivery even in Doze mode.
 * - On Android 12+, SCHEDULE_EXACT_ALARM permission is required; this class
 *   detects whether exact alarms are available and falls back gracefully.
 * - AlarmManager alarms survive app process death but are cleared on reboot.
 *   BootReceiver re-registers them after reboot.
 */
class ScheduleManager(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /**
     * Returns true if the app can schedule exact alarms.
     *
     * On Android 12+ (API 31+), exact alarms require the SCHEDULE_EXACT_ALARM
     * permission which the user must grant in Settings.
     */
    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true // Always available before Android 12
        }
    }

    /**
     * Schedules (or reschedules) the alarm for a message.
     *
     * If exact alarms are not available, falls back to an inexact alarm
     * using setAndAllowWhileIdle. This means the delivery may be delayed
     * by up to 15 minutes or more depending on the device/manufacturer.
     *
     * @param message The message to schedule. Must have a non-null nextRunAt.
     */
    fun schedule(message: ScheduledMessage) {
        val triggerAt = message.nextRunAt ?: run {
            Log.w(TAG, "schedule() called with null nextRunAt for id=${message.id}")
            return
        }

        val intent = buildIntent(message.id)

        if (canScheduleExactAlarms()) {
            Log.d(TAG, "Scheduling exact alarm for id=${message.id} at $triggerAt")
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
        } else {
            Log.w(TAG, "Exact alarms not available; using inexact for id=${message.id}")
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, intent)
        }
    }

    /**
     * Cancels the alarm for a message (if any).
     */
    fun cancel(scheduleId: Long) {
        Log.d(TAG, "Cancelling alarm for id=$scheduleId")
        val intent = buildIntent(scheduleId)
        alarmManager.cancel(intent)
    }

    /**
     * Builds the PendingIntent for a schedule.
     * Uses FLAG_UPDATE_CURRENT so re-registering the same ID updates the time.
     */
    private fun buildIntent(scheduleId: Long): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_ALARM
            putExtra(EXTRA_SCHEDULE_ID, scheduleId)
        }
        // Request code must be unique per schedule. Safe to cast to Int for IDs < 2^31.
        val requestCode = (scheduleId and 0x7FFFFFFF).toInt()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val EXTRA_SCHEDULE_ID = "schedule_id"
    }
}
