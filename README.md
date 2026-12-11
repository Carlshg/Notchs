# Notchs

An Android camera notch inspired by Nusa, designed for the Nothing Phone (3). Tap the pill below the front camera to open Music, Focus or Day. Tap the date row or anywhere outside the panel to close it. The preview in the app uses the same controls as the floating notch. [Nusa for Windows](https://rama2555.github.io/nusa/)

## Install on your phone

1. Download the APK on your phone, open it and choose **Install**. [Download Notchs 1.0 for Android](https://github.com/Carlshg/Notchs/raw/refs/heads/main/downloads/Notchs-1.0.apk)
2. Open **Notchs → Enable notch**. In Android settings, select **Notchs** and allow **Display over other apps**, then return to the app.
3. To use your music player, open **Media controls** and grant Android notification access to **Notchs media controls**. To receive a notification when a focus session ends, enable **Timer alerts**.

Media and alert access are optional. The preview, timer and checklist work with the overlay switched off.

## Using the notch

| View | Controls |
| --- | --- |
| Music | Shows the title, artist and available cover art from an active Android media session. Play, pause and skip buttons follow the controls supported by the player. |
| Focus | Choose 15, 25 or 45 minutes. Start, pause, resume or reset the session. A running or paused timer gets priority in the compact pill. |
| Day | See the date, time and battery level. Check off tasks in the notch. Open the checklist to add or remove items using the phone keyboard. |

The notch aligns itself to the camera bounds Android reports. Its controls sit below the system status bar. Phones without a top cutout get a centered pill. Use **Notch position** to fine-tune the horizontal and vertical offsets. The notch hides on the lock screen and, by default, in landscape. Use **Turn off notch** in the app or its ongoing notification to stop it.

Settings and tasks stay in app storage. Notchs uses notification access to control media sessions. The app requests no internet permission and does not read or store notification text. Android can delay the timer notification during deep sleep. The countdown uses elapsed time and catches up when the screen wakes. Rebooting clears an active countdown. Open Notchs after restarting the phone to resume the overlay.

## Build and test

The downloadable APK is the debug build from the Android 15 phone checks. Each successful CI build also includes its APK as the **Notchs-Android** artifact. [Verified build](https://github.com/Carlshg/Notchs/actions/runs/48790559063)

Building locally requires JDK 17 and the Android SDK with platform 35. The app supports Android 11 (API 30) and later.

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

With a connected test phone or emulator, run `./gradlew :app:connectedDebugAndroidTest`. CI uses an Android 15 emulator with a simulated camera cutout to exercise tapping the notch over the launcher, rotation, media transport, the timer and the checklist. The Actions APK uses the runner’s debug signing key. For repeat installations that preserve app data across builds, use the same local signing key.
