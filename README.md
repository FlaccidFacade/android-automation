# Scheduled SMS

A complete, sideloadable Android application for scheduling SMS text messages to be sent automatically at specified dates and times.

## Overview

Scheduled SMS allows you to:
- Create one-time SMS messages to be sent at a specific date and time
- Create recurring messages (daily, weekdays, weekly on specific days, monthly)
- View, edit, enable/disable, and delete scheduled messages
- View a complete history of sent, failed, and missed messages
- Survive device reboots and time-zone changes

This app is designed for **personal sideloaded use**. It does not use the internet, does not upload any data, and has no analytics or advertising.

## Requirements

| Requirement | Version |
|-------------|---------|
| Android Studio | Hedgehog (2023.1.1) or newer |
| JDK | 17 |
| Android SDK | API 35 (Android 15) |
| Minimum Android | API 26 (Android 8.0 Oreo) |
| Target Android | API 35 (Android 15) |
| Gradle | 8.7 |

## Building

### Clone or open the project

```
git clone <repository-url>
cd android-automation
```

Open the folder in Android Studio and wait for the Gradle sync to complete.

### Debug build

```bash
./gradlew assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`

### Release build

A release build requires a signing keystore. To build an unsigned release for testing:

```bash
./gradlew assembleRelease
```

Output APK: `app/build/outputs/apk/release/app-release-unsigned.apk`

For a signed release, see `docs/INSTALL.md`.

## Installing on Android

### Via USB (ADB)

1. Enable Developer Options on your phone:
   - Go to **Settings > About phone**
   - Tap **Build number** 7 times
   - Go back to **Settings > Developer options**
   - Enable **USB debugging**

2. Connect your phone to your computer via USB and accept the debugging prompt.

3. Verify the device is recognized:
   ```bash
   adb devices
   ```

4. Install the APK:
   ```bash
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```

### Without USB

1. Copy the APK to your phone (via email, cloud storage, or cable).
2. On your phone, open the APK file.
3. Android will ask you to allow installation from unknown sources. Go to **Settings > Install unknown apps** and allow your file manager or browser.
4. Install the APK.

## First Launch

1. **Launch the app** — tap the "Scheduled SMS" icon.
2. **Grant SMS permission** — the Settings screen will prompt you to grant the Send SMS permission. This is required for the app to send messages.
3. **Grant exact alarm access** (Android 12+) — go to Settings in the app, then tap "Open Settings" under Exact Alarms. Grant access in **Settings > Apps > Special app access > Alarms & reminders**.
4. **Create your first schedule** — tap the + button on the main screen.
5. **Test safely** — create a schedule 2–3 minutes in the future to yourself to verify it works.

## Permissions

| Permission | Purpose |
|------------|---------|
| `SEND_SMS` | Required to send scheduled text messages |
| `RECEIVE_BOOT_COMPLETED` | Required to restore scheduled alarms after device reboot |
| `SCHEDULE_EXACT_ALARM` | Required on Android 12+ for precise message delivery timing |
| `POST_NOTIFICATIONS` | Required on Android 13+ to show send result notifications |

The app does **not** request:
- `READ_CONTACTS` or `WRITE_CONTACTS`
- `INTERNET`
- `READ_SMS` or `RECEIVE_SMS`
- Location permissions

## Battery Optimization

On some devices, battery optimization may kill the app's background processes, delaying or preventing alarm delivery. This is especially common on:

- **Samsung (One UI)**: May need to add the app to the "Never sleeping apps" list in Battery settings
- **Xiaomi (MIUI)**: May need to set Battery saver to "No restrictions" for this app
- **Huawei (EMUI)**: May need to enable "App launch" and disable optimization
- **OnePlus (OxygenOS)**: Check "Battery optimization" and set to "Don't optimize"

The Settings screen in the app will show you your current battery optimization status and link to the relevant settings.

## Reboot Behavior

After a device reboot:
- **Active recurring schedules** are automatically rescheduled for their next future occurrence.
- **One-time schedules** whose scheduled time passed while the device was off are marked as **MISSED** and recorded in history. They are not sent automatically after reboot to avoid surprising behavior.
- **Disabled schedules** are not rescheduled.

## Time Zone Handling

All schedules are based on the **device's local time zone**. When the device time zone changes (e.g., while traveling), all active alarms are recalculated and rescheduled automatically. This is handled by the `TimeChangeReceiver`.

Daylight saving time (DST) transitions are handled correctly using Java's `ZonedDateTime` API.

## Limitations

See `docs/ANDROID_LIMITATIONS.md` for a detailed discussion of platform limitations.

Key points:
- Android does **not guarantee** exact alarm delivery on all devices
- Manufacturer-specific battery management may delay or prevent delivery
- Very precise timing (within seconds) is not guaranteed
- Multi-part SMS messages (>160 characters) are sent as separate parts and may arrive out of order on older networks

## Troubleshooting

| Issue | Solution |
|-------|---------|
| SMS not sending | Check Settings > grant SMS permission |
| Alarm not firing | Check Settings > grant Exact Alarm access; disable battery optimization |
| App killed by manufacturer | See Battery Optimization section above |
| "Unknown sources" blocked | Go to Settings > Install unknown apps and allow your file manager |
| Device has no SMS capability | The app will display an error; SMS requires a SIM card and cellular plan |
| Messages missed after reboot | Expected behavior for one-time messages — check History screen |

## Architecture

See `docs/ARCHITECTURE.md` for the full architecture documentation.

**Package structure:**
```
com.example.scheduledsms
├── alarm/          AlarmManager abstraction, BroadcastReceivers
├── data/
│   ├── db/         Room entities, DAOs, database, converters
│   └── repository/ Repository layer
├── domain/
│   ├── model/      Domain models and sealed classes
│   └── usecase/    RecurrenceCalculator
├── service/        SmsSender abstraction
└── ui/
    ├── navigation/ Navigation graph
    ├── screens/    Compose screens and ViewModels
    └── theme/      Material 3 theme
```

## Package Name

The application ID is `com.example.scheduledsms`. To change it:
1. Update `applicationId` in `app/build.gradle.kts`
2. Update `namespace` in `app/build.gradle.kts`
3. Move source files to the new package directory
4. Update all `package` declarations at the top of each Kotlin file

## License

Personal use. No warranty.
