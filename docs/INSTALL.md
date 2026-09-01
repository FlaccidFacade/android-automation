# Installation Guide

A step-by-step guide for installing Scheduled SMS on your Android phone. No prior Android development experience required.

## Part 1: Set Up Android Studio

### Step 1: Download Android Studio

1. Go to https://developer.android.com/studio
2. Click **Download Android Studio**
3. Accept the terms and download the installer
4. Run the installer and follow the prompts (use default options)
5. When Android Studio starts, complete the setup wizard (download the Android SDK when prompted)

### Step 2: Open the Project

1. Open Android Studio
2. Click **Open** (or **File > Open**)
3. Navigate to the folder where you downloaded this project
4. Click **OK**
5. Wait for the **Gradle sync** to complete (progress bar at the bottom)

If Android Studio asks to install missing SDK components, click **Install** and accept.

## Part 2: Build the APK

### Step 3: Build the Debug APK

In Android Studio:
1. Go to **Build > Build Bundle(s) / APK(s) > Build APK(s)**
2. Wait for the build to complete (may take 2–5 minutes the first time)
3. A notification will appear: "Build successful"

Alternatively, open a Terminal (Mac/Linux) or Command Prompt (Windows) in the project folder and run:

**Mac/Linux:**
```bash
./gradlew assembleDebug
```

**Windows:**
```cmd
gradlew.bat assembleDebug
```

### Step 4: Locate the APK

The APK file is located at:
```
app/build/outputs/apk/debug/app-debug.apk
```

In Android Studio: click the **locate** link in the build notification.

## Part 3: Install on Your Android Phone

Choose **Method A** (USB) or **Method B** (file copy).

### Method A: Install via USB (Recommended)

#### Step 5A: Enable Developer Options

On your Android phone:
1. Go to **Settings**
2. Tap **About phone**
3. Find **Build number** and tap it **7 times** quickly
4. You'll see "You are now a developer!"
5. Go back to **Settings** — you'll see **Developer options**
6. Open **Developer options** and enable **USB debugging**

#### Step 6A: Install ADB (Platform Tools)

ADB (Android Debug Bridge) comes with Android Studio.

**Mac/Linux:** Add to your PATH or run from Android SDK directory:
```bash
~/Library/Android/sdk/platform-tools/adb
```

**Windows:**
```
C:\Users\<YourName>\AppData\Local\Android\Sdk\platform-tools\adb.exe
```

Or install directly: https://developer.android.com/tools/releases/platform-tools

#### Step 7A: Connect and Verify

1. Connect your phone to your computer with a USB cable
2. On your phone, accept the **"Allow USB debugging?"** prompt
3. Open a terminal and run:
   ```bash
   adb devices
   ```
   You should see your device listed, e.g.:
   ```
   List of devices attached
   ABC12345DEF   device
   ```

#### Step 8A: Install the APK

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

You should see:
```
Performing Streamed Install
Success
```

### Method B: Install Without USB

#### Step 5B: Copy the APK to your Phone

- Email the APK to yourself and open it on your phone, OR
- Upload to Google Drive/Dropbox and download it on your phone, OR
- Use a USB cable to copy the file to your phone storage

#### Step 6B: Allow Unknown Sources

On your phone:
- **Android 8+**: Go to **Settings > Apps > Special app access > Install unknown apps**, then allow your file manager or browser
- **Older Android**: Go to **Settings > Security** and enable **Unknown sources**

#### Step 7B: Install the APK

Open your file manager app, navigate to where you saved the APK, and tap it to install.

## Part 4: First Launch

### Step 8: Open the App

Find "Scheduled SMS" in your app drawer and tap it.

### Step 9: Grant SMS Permission

1. Tap **Settings** (bottom navigation bar)
2. Under "Permissions", tap **Grant** next to "Send SMS"
3. Tap **Allow** in the system permission dialog

### Step 10: Grant Exact Alarm Access (Android 12+)

If you're on Android 12 or newer:
1. In the app, go to **Settings**
2. Under "Alarm Access", tap **Open Settings**
3. Find "Scheduled SMS" in the list and enable it
4. Go back to the app

Without this, messages may still be delivered but could be delayed by minutes.

### Step 11: (Optional) Disable Battery Optimization

For the most reliable delivery:
1. In the app, go to **Settings**
2. Tap **Battery Settings**
3. Find "Scheduled SMS" and set it to "Don't optimize" or "Unrestricted"

### Step 12: Create a Test Schedule

1. Tap the **+** button on the home screen
2. Enter your own phone number in the "Phone Number" field
3. Type a short message
4. Set the date to today and the time to 2 minutes from now
5. Tap **Save Schedule**
6. Wait 2 minutes — you should receive the SMS!

## Troubleshooting

**"App not installed" error during ADB install:**
- Make sure USB debugging is enabled
- Try: `adb install -r app-debug.apk` (the `-r` flag allows reinstall)

**"Parse error" when installing manually:**
- The APK may be corrupted. Rebuild or re-download it.

**"INSTALL_FAILED_TEST_ONLY":**
- Use `adb install -t app-debug.apk`

**App crashes immediately:**
- Check that you're running Android 8.0 (Oreo) or newer

**Scheduled message not sent:**
- Check the Settings screen in the app for permission and alarm status
- Check History to see if there's an error message
