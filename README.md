# CustomNotifier

**English | [Русский](README.ru.md)**

Custom vibration patterns for Android notifications. Choose which apps to monitor and recognize notifications by their vibration.

[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/oreo)
[![Version](https://img.shields.io/badge/version-1.4-blue)](dist/CustomNotifier-1.4-release.apk)

### [Download CustomNotifier 1.4 for Android](dist/CustomNotifier-1.4-release.apk?raw=true)

Requires Android 8.0 or later. APK SHA-256: `51fa4e514a611fa7135413d9765c31c7c324d8250e227f49ba65ebccda8fff84`.

## Features

- Set a general vibration pattern or individual profiles for apps.
- Choose a preset, number of repetitions and vibration strength.
- Monitor all apps or only those you select.
- Use the interface in English or Russian; by default it follows the system language.
- Works offline. Notification contents are not saved or sent to a server.

## Permissions and privacy

**Notification access is the only access you need to grant manually.** Android grants the normal `VIBRATE` permission automatically. The app does not request internet access, accessibility access or root.

Notification access allows CustomNotifier to read notifications, potentially including their contents. Grant it only if you trust the app. Notification contents are not saved. App package names seen by the listener are stored locally for the app picker.

## Installation and setup

1. Download the APK above and open it on your Android device. If prompted, allow installation from the source you used. Install CustomNotifier and open it.
2. Tap **Notification access** in the app, select **CustomNotifier**, and enable access. The exact wording and location may vary by device.
3. If Android blocks the switch for an app installed from an APK, open the system **App info** screen for CustomNotifier, tap the three-dot menu and select **Allow restricted settings**, then return to notification access and enable it. Only you can change this setting.
4. Return to CustomNotifier and check that access is granted and the listener is connected. If needed, reconnect the listener or turn notification access off and on again.
5. Select all apps or choose specific apps, save your selection, set and save a vibration profile, then use the vibration test. Finally, receive a new notification from another app with CustomNotifier in the background.

If you have an older separate installation of CustomNotifier, disable its notification access to avoid duplicate vibrations. Version 1.4 can update versions 1.1–1.3 signed with the same key. The original `com.example.notifier` package remains a separate app.

## Behaviour and limitations

- CustomNotifier respects silent mode and Do Not Disturb. System notification vibration settings must also allow vibration.
- It adds its own vibration; it cannot reliably cancel another app's vibration. To avoid two patterns, disable vibration for the relevant notification channel in the source app while leaving that channel's notifications enabled.
- Older notifications present when the listener connects are not replayed. Some updates, ongoing notifications and group summaries are ignored; events close together may be combined.
- Actual vibration strength depends on the device and system settings. A successful vibration API call does not confirm that the motor physically vibrated.
- Install the app in the user profile receiving notifications. After a reboot, unlock that profile before using the app.
- Language selection in version 1.4 has not yet been tested on a physical device.

## Building from source

The project uses JDK 17, Gradle 8.13, Android Gradle Plugin 8.11.1, Kotlin 2.1.20, Android SDK 36 and Build Tools 35.0.0. Set up the SDK in `local.properties` and set `JAVA_HOME`. For a new local signing key, run `./prepare-signing.ps1` once on Windows. Then run:

```powershell
./gradlew.bat --no-daemon testDebugUnitTest lintRelease assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/`. Without `signing.properties`, the release is unsigned. Keep your signing key and `signing.properties` private and backed up; updates must use the same signing key. See the [Russian documentation](README.ru.md) for further build details and technical behaviour.

## Android documentation

- [Notification listener service](https://developer.android.com/reference/android/service/notification/NotificationListenerService)
- [Allow restricted settings](https://support.google.com/android/answer/12623953?hl=en)
- [Vibrator](https://developer.android.com/reference/android/os/Vibrator)
