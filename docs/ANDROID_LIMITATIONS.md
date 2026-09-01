# Android Platform Limitations

This document describes known Android platform limitations and manufacturer-specific behaviors that affect scheduled SMS delivery.

## Alarm Delivery

### Doze Mode (Android 6.0+)

Android's Doze mode reduces background CPU and network activity when the device is idle. The app uses `setExactAndAllowWhileIdle()` which is specifically designed to work during Doze. However:

- Doze maintenance windows are spread out as the device stays idle longer
- "Very" long Doze periods may still experience some delay
- Most real-world use cases (check every few hours) are not significantly affected

### Exact Alarm Permission (Android 12+)

On Android 12 (API 31) and higher, apps must have the `SCHEDULE_EXACT_ALARM` permission to use `setExactAndAllowWhileIdle()`. This permission requires the user to explicitly grant it in **Settings > Apps > Special app access > Alarms & reminders**.

Without this permission:
- The app falls back to `setAndAllowWhileIdle()`
- Delivery may be delayed by 15 minutes or more
- The Settings screen will warn you and provide a link to grant access

### AlarmManager Batching

Android may batch alarms from multiple apps together to save battery. Exact alarms (when permission is granted) bypass this batching.

## Background Execution

### Battery Optimization

Android's Battery Optimization system (Doze, App Standby, Background Limits) can interfere with scheduled execution. Since API 26 (Android 8.0), background restrictions have been progressively tightened.

**This app uses AlarmManager (not WorkManager, not background services)** specifically because AlarmManager is the recommended mechanism for time-based triggering. However, some manufacturers add additional restrictions on top of Android's baseline.

### Manufacturer-Specific Restrictions

Different Android manufacturers implement aggressive battery optimization that goes beyond standard Android behavior:

#### Samsung (One UI)
- "Sleeping apps" feature kills unused apps
- Solution: Go to **Settings > Battery > Background usage limits** and add the app to **Never sleeping apps**

#### Xiaomi (MIUI)
- Aggressive background kill
- Solution: **Settings > Apps > Manage apps > Scheduled SMS > Battery saver** → set to "No restrictions"
- Also: **Settings > Apps > Manage apps > Scheduled SMS > Autostart** → enable

#### Huawei / Honor (EMUI / MagicUI)
- Very aggressive background process management
- Solution: **Settings > Battery > App launch** → find the app and enable Manual management, then enable "Run in background", "Auto-launch", and "Secondary launch"

#### OnePlus (OxygenOS)
- Battery optimization settings per app
- Solution: **Settings > Battery > Battery optimization** → find the app and select "Don't optimize"

#### Oppo / Realme (ColorOS)
- Similar to Huawei
- Solution: App-level battery settings > enable background activity

#### Vivo (Funtouch OS)
- Background app management may prevent alarms
- Solution: **i Manager > App Management > Autostart** and add the app

**Reference**: https://dontkillmyapp.com/ — a comprehensive guide to manufacturer restrictions.

## SMS Sending

### Multipart Messages (>160 characters)

SMS has a 160 character limit per message part (using GSM-7 encoding). Messages longer than 160 characters are sent as multiple parts:
- Each part can carry 153 characters (7 characters used for part concatenation header)
- Parts are sent independently and may arrive out of order on some networks
- Each part is billed as a separate SMS by most carriers
- The app displays the part count in the message composition screen

Unicode characters (emoji, non-Latin scripts) reduce the single-part limit to 70 characters and the multipart-part limit to 67 characters. The app uses standard Android `SmsManager.divideMessage()` which handles this automatically.

### SMS Capability

Not all Android devices have SMS capability:
- Tablets without cellular modems cannot send SMS
- Devices without an active SIM card cannot send SMS
- VoIP-only devices may not support SMS

The app checks `PackageManager.FEATURE_TELEPHONY` and displays a clear error if SMS is not available.

### International Numbers

The app accepts numbers in international format (e.g., `+15551234567`, `+447911123456`). It validates that the number contains 7–15 digits and allows `+`, spaces, hyphens, parentheses in the input. The raw number (as entered) is stored and passed to `SmsManager`. Android's SmsManager handles routing.

For domestic numbers without a country code, behavior depends on the device's SIM country setting.

## Delivery Guarantees

**There is no guaranteed SMS delivery.** Factors that can prevent delivery include:

- No cellular signal
- Blocked by carrier
- Recipient phone is off or unreachable
- SMS sending permission revoked
- Device in airplane mode
- Manufacturer background restrictions (see above)
- Android alarms cleared (by reboot — handled by BootReceiver)
- Exact alarm access revoked by user after scheduling

The app records every send attempt in the history with a success/failure status based on the `SmsManager` sent-intent callback. However, this callback confirms the message was **handed to the carrier**, not that the recipient **received** it.

## Time and Time Zone

### Device Clock Changes

If the user manually changes the system clock (or it changes due to NTP), all pending AlarmManager alarms are affected. The `TimeChangeReceiver` listens for `ACTION_TIME_SET` and recalculates all alarms.

### Daylight Saving Time

DST transitions are handled by using `ZonedDateTime.atZone()` for all epoch-millis conversions. A message scheduled for "8:30 AM" will fire at 8:30 AM local time even if DST shifts the clock.

Note: During the "spring forward" hour (e.g., 2:00–3:00 AM doesn't exist in some zones), any message scheduled during that window will fire immediately after the transition.

### Time Zone Changes

The `TimeChangeReceiver` handles `ACTION_TIMEZONE_CHANGED`. All active schedules are recalculated in the new time zone. A message scheduled for "8:30 AM New York time" that hasn't fired yet will be rescheduled to 8:30 AM in the new time zone.

## Reboot Behavior

### AlarmManager alarms are cleared on reboot

This is a fundamental Android limitation. All AlarmManager alarms are erased when the device reboots. The app handles this with `BootReceiver` which:
1. Receives `BOOT_COMPLETED` (and `LOCKED_BOOT_COMPLETED` for direct-boot)
2. Loads all active schedules from Room (which survives reboot)
3. Re-registers all pending alarms

One-time messages whose time passed during reboot are marked MISSED rather than sent late, because sending a days-old message automatically could be unexpected and potentially embarrassing.

### Lock Screen and Encryption

On devices with encrypted storage (all modern Android devices), `BOOT_COMPLETED` may not be received until the user unlocks the device after reboot. The app also listens for `LOCKED_BOOT_COMPLETED` which fires earlier (with access to credential-encrypted storage). Room uses credential-encrypted storage by default, so alarms may not be restored until the first unlock after reboot.
