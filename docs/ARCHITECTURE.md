# Architecture

## Overview

Scheduled SMS follows a clean architecture approach with a unidirectional data flow:

```
UI Layer (Compose + ViewModel)
       ↓↑
Repository Layer
       ↓↑
Data Layer (Room Database)
       ↓↑
Domain Layer (Models + RecurrenceCalculator)
```

The alarm/SMS path is separate:

```
AlarmManager → AlarmReceiver → ScheduleManager + SmsSender → Room + History
```

## Package Structure

```
com.example.scheduledsms
├── ScheduledSmsApp.kt          Application class (manual DI root)
├── alarm/
│   ├── AlarmReceiver.kt        Processes fired alarms (send SMS, record history, reschedule)
│   ├── BootReceiver.kt         Restores alarms after device reboot
│   ├── ScheduleManager.kt      AlarmManager abstraction
│   └── TimeChangeReceiver.kt   Recalculates alarms on time/tz changes
├── data/
│   ├── db/
│   │   ├── AppDatabase.kt      Room singleton database
│   │   ├── Converters.kt       TypeConverters for Room
│   │   ├── EntityMapper.kt     Domain↔Entity mapping extensions
│   │   ├── MessageHistoryDao.kt
│   │   ├── MessageHistoryEntity.kt
│   │   ├── ScheduledMessageDao.kt
│   │   └── ScheduledMessageEntity.kt
│   └── repository/
│       └── ScheduledMessageRepository.kt  Single data access point
├── domain/
│   ├── model/
│   │   ├── MessageHistory.kt   History domain model
│   │   ├── RecurrenceConfig.kt (sealed class, part of ScheduledMessage.kt)
│   │   ├── ScheduledMessage.kt Core domain model
│   │   └── SmsResult.kt        SMS send result sealed class
│   └── usecase/
│       └── RecurrenceCalculator.kt  Next-run calculation logic
├── service/
│   └── SmsSender.kt            SmsManager abstraction
└── ui/
    ├── MainActivity.kt
    ├── navigation/
    │   └── AppNavigation.kt    Jetpack Navigation Compose graph
    ├── screens/
    │   ├── create/             CreateEditScreen + CreateEditViewModel
    │   ├── details/            DetailsScreen + DetailsViewModel
    │   ├── history/            HistoryScreen + HistoryViewModel
    │   ├── home/               HomeScreen + HomeViewModel
    │   └── settings/           SettingsScreen + SettingsViewModel
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

## Database Model

### `scheduled_messages` table

| Column | Type | Description |
|--------|------|-------------|
| id | INTEGER PK | Auto-generated primary key |
| recipient | TEXT | Phone number as entered |
| messageBody | TEXT | SMS text content |
| scheduleType | TEXT | ONE_TIME or RECURRING |
| scheduledDate | TEXT | ISO-8601 date (e.g. 2026-10-15) |
| scheduledTime | TEXT | ISO-8601 time (e.g. 08:30) |
| recurrenceConfig | TEXT | Encoded recurrence (e.g. WEEKLY:1,3,5) |
| enabled | INTEGER | 0 or 1 |
| createdAt | INTEGER | Epoch millis |
| updatedAt | INTEGER | Epoch millis |
| nextRunAt | INTEGER | Epoch millis of next alarm |
| lastRunAt | INTEGER | Epoch millis of last execution |
| status | TEXT | PENDING, SENT, FAILED, MISSED, PAUSED, CANCELLED |

### `message_history` table

| Column | Type | Description |
|--------|------|-------------|
| id | INTEGER PK | Auto-generated |
| scheduledMessageId | INTEGER FK | References scheduled_messages.id (SET_DEFAULT on delete) |
| recipient | TEXT | Recipient at time of send |
| messageBody | TEXT | Message content at time of send |
| attemptedAt | INTEGER | Epoch millis |
| result | TEXT | SUCCESS, FAILED, MISSED, PERMISSION_DENIED, etc. |
| errorMessage | TEXT | Human-readable error description |

## Scheduling Flow

```
User creates/edits schedule
        ↓
CreateEditViewModel.save()
        ↓
RecurrenceCalculator.nextRunAt() → calculates next epoch-millis
        ↓
ScheduledMessageRepository.saveSchedule() → Room INSERT/UPDATE
        ↓
ScheduleManager.schedule() → AlarmManager.setExactAndAllowWhileIdle()
        ↓
[time passes — alarm fires]
        ↓
AlarmReceiver.onReceive()
        ↓
1. Load schedule from Room
2. Verify schedule exists and is enabled
3. SmsSender.send() → SmsManager API
4. Record result in message_history
5. Update scheduled_messages status
6. For RECURRING: RecurrenceCalculator.nextRunAt() → schedule next alarm
```

## Alarm Architecture

- **Unique PendingIntent per schedule**: Uses `scheduleId` as the AlarmManager request code, ensuring each schedule has exactly one pending alarm.
- **FLAG_UPDATE_CURRENT**: Re-scheduling the same ID replaces the existing alarm (no duplicates).
- **setExactAndAllowWhileIdle**: Delivers alarms even in Doze mode (Android 6+).
- **Fallback**: If `canScheduleExactAlarms()` returns false (Android 12+ without permission), falls back to `setAndAllowWhileIdle`.

## SMS Flow

```
SmsSender.send(recipient, body)
        ↓
1. Check hasSmsCapability() → return NoSmsCapability if false
2. Check hasPermission() → return PermissionDenied if false
3. getSmsManager() (API-version-aware)
4. divideMessage() → single or multipart
5. sendTextMessage() / sendMultipartTextMessage()
6. Wait for sent broadcast (with 30s timeout)
7. Return SmsResult.Success or SmsResult.Failure
```

## Boot Recovery

```
Device reboots
        ↓
BootReceiver.onReceive() (BOOT_COMPLETED / LOCKED_BOOT_COMPLETED)
        ↓
repository.getAllActiveSchedules()
        ↓
For each schedule:
  ONE_TIME: if nextRunAt > now → re-register alarm
            if nextRunAt ≤ now → record MISSED in history
  RECURRING: RecurrenceCalculator.nextRunAt(after=now) → re-register
```

## Recurrence Calculation

`RecurrenceCalculator.nextRunAt()` returns the next epoch-millis strictly after a given time. All calculations use the device's current `ZoneId` to correctly handle DST. The calculation is **timezone-aware**: it converts to a `LocalDateTime` in the device timezone, finds the next matching date/time, then converts back to epoch millis using `atZone().toInstant()`.

Monthly recurrences cap at day 28 to guarantee the day exists in every month (February limitation).

## Error Handling

| Scenario | Handling |
|----------|---------|
| SMS permission denied | AlarmReceiver records PERMISSION_DENIED history entry |
| No SMS capability | AlarmReceiver records NO_SMS_CAPABILITY history entry |
| Schedule deleted before alarm fires | AlarmReceiver detects null from DB, silently exits |
| Schedule disabled before alarm fires | AlarmReceiver detects enabled=false, cancels alarm, exits |
| Database failure | Exception caught in AlarmReceiver, logged |
| SMS send failure | Records FAILED history entry with error message |
| Alarm not exact (no permission) | Falls back to inexact alarm; documented to user in Settings |
| Device rebooted | BootReceiver restores all active alarms |
| Time/timezone changed | TimeChangeReceiver recalculates and re-registers all alarms |

## Testing Strategy

- **Unit tests** (`src/test/`): RecurrenceCalculator logic and Room TypeConverters — no Android dependencies required
- **Instrumentation tests** (`src/androidTest/`): Room database operations
- **SMS sending**: Uses a real `SmsSender` with a real `SmsManager`, but tests verify the abstraction's capability/permission checks
