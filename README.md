# ToDo

ToDo is an offline Android app for personal planning. It opens on the device’s current calendar day. Add a task from Today, mark it complete when finished, or choose another date to see tasks that started or were completed on that day. Tasks and dates are saved on the device.

## Build and test

Use JDK 17 and Android SDK Platform 35. Set `ANDROID_HOME` to your SDK directory or open the project in Android Studio to configure the SDK. On Windows, run `gradlew.bat` in place of `./gradlew`.

```sh
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest
```

The UI test requires an Android device or emulator running API 26 or higher. It exercises task creation, completion, date navigation, and opening the app again with the saved task.
