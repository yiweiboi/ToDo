# ToDo

ToDo is an offline Android app for personal planning. It opens on the device’s current calendar day. Add a task from Today and choose a Start Date to schedule or backdate it. Set an optional Due Date to track a deadline. Unfinished tasks carry forward through Today and show as **Overdue** after their Due Date. Future lists show tasks scheduled to start or due on the selected day, including tasks completed early.

The daily list shows each task’s status as of the selected day. Tasks completed after their Due Date show as **Completed Late** on the Completion Date. Tap a task’s content to edit its title or dates. Use the left arrow to save and return. If an edit is invalid, the editor stays open so you can correct it. Use the checkbox on **Today** to mark a task complete or reopen it. You can also reopen a task by clearing its **Completion Date** in the editor. Touch and hold a task to select it for deletion. Daily and weekly reviews reflect the task’s saved dates.

The Daily Entry preview appears below the tasks. Use the arrows beside the date to move one day at a time. Open the navigation drawer with the menu button or swipe right from the upper left edge. Use **Today** to return to the current day, **Choose Date** to jump to a date, or **Weekly Entry** to open the selected day’s week.

## Move your records to another phone

Open **Backup** from the navigation drawer and choose **Export backup**. Save the JSON file to a local folder. It contains all tasks and their dates, Daily Entries, and Weekly Entries.

Transfer the file to your new phone. In a fresh installation of ToDo, open **Backup**, choose **Restore backup**, and select the file. Both actions work offline without an account.

## Build and test

Use JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` to your SDK directory or open the project in Android Studio to configure the SDK. On Windows, run `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest
```

The UI tests require an Android device or emulator running API 26 or higher. They exercise task creation, rollover, date navigation, future scheduling, deadline validation, early and late completion, historical date corrections, undo, saved journal entries, and an offline backup round trip through the Android file picker.
