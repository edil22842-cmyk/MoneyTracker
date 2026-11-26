# Money Tracker 1.0.0

A simple Android personal finance tracker built with Kotlin and Jetpack Compose.

## Features
- Add income and expense entries
- Automatic balance calculation in EUR
- Categories
- Local persistence using Android SharedPreferences
- Delete individual entries
- Basic income/expense summary

## Build locally
Requirements: Android Studio, JDK 17, Android SDK 36, Gradle 8.13.

Open this folder in Android Studio and let Gradle sync. Then choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

Or run:
```bash
gradle :app:assembleDebug
```

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Build with GitHub Actions
1. Create a GitHub repository named `MoneyTracker`.
2. Upload the contents of this project to the repository (the `.github` folder must be included).
3. Open the **Actions** tab and enable workflows if GitHub asks.
4. Run **Build Money Tracker APK** or push a commit to `main`.
5. Open the successful workflow run, find **Artifacts**, and download `MoneyTracker-debug-apk`.
6. Extract the ZIP and install `app-debug.apk` on your Android phone.

## Notes
- This is an early development build, not a Play Store release.
- The debug APK is intended for personal testing.
- Data is stored locally on the device. Uninstalling the app or clearing its storage can erase the data.
- The app currently uses SharedPreferences for lightweight local storage. A later release can migrate to Room.
