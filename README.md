# ToDo

ToDo is an offline Android app for personal planning. It opens on the device’s current calendar day. Add a task from Today and choose a Start Date to schedule or backdate it. Set an optional Due Date to track a deadline. Unfinished tasks carry forward through Today and show as **Overdue** after their Due Date. Future lists show tasks scheduled to start or due on the selected day, including tasks completed early.

The daily list shows each task’s status as of the selected day. Tasks completed after their Due Date show as **Completed Late** on the Completion Date. Use **Edit dates** to correct dates or **Undo completion** to reopen a task. Daily lists reflect those changes using the task’s current dates, which are saved on the device.

## Build and test

Use JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` to your SDK directory or open the project in Android Studio to configure the SDK. On Windows, run `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest
```

The UI tests require an Android device or emulator running API 26 or higher. They exercise task creation, rollover, date navigation, future scheduling, deadline validation, early and late completion, historical date corrections, undo, and reopening the app with a saved task.
