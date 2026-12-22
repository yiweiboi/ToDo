# ToDo

ToDo is an offline Android app for personal planning. It opens on the device’s current calendar day. Add a task from Today and choose a Start Date to schedule or backdate it. Unfinished tasks carry forward through Today. Future lists show tasks scheduled to start on that date. Use **Edit dates** to correct a Start Date or record a past Completion Date, and **Undo completion** to reopen a task. Tasks and dates are saved on the device.

## Build and test

Use JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` to your SDK directory or open the project in Android Studio to configure the SDK. On Windows, run `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest
```

The UI tests require an Android device or emulator running API 26 or higher. They exercise task creation, rollover, date navigation, future scheduling, completion, invalid dates, undo, and reopening the app with a saved task.
