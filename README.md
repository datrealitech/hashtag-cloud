# Hash Cloud

Native Android app (Kotlin, Jetpack Compose) for sharing files in hashtags:
create a hashtag, drop files into it, lock it with a password, and keep
private files in Personal Storage.

## Build

```
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest
```

Needs JDK 17+ and the Android SDK (platform 35). Point `local.properties` at it
with `sdk.dir=...` or open the project in Android Studio.

## What is local-only for now

All data lives on the device in `CloudRepository`; there is no backend yet.

- **Sign-in**: set `GOOGLE_WEB_CLIENT_ID` in `gradle.properties` to enable
  Google sign-in. While it is blank the app asks for a name and keeps the
  profile on the device.
- **Join hashtag**: needs a backend; the dialog says so.
- **hashcloud+**: the subscribe button flips a local flag that raises the quota
  from 1 GB to 1,000 GB. No Play Billing, nothing is charged.
- **Terms / Privacy links**: placeholders in `ui/AppRoot.kt`.
