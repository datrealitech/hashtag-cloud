# Hash Cloud

Native Android app (Kotlin, Jetpack Compose) for sharing files in hashtags:
create a hashtag, drop files into it, let others join by name (optionally
behind a password), and keep private files in Personal Storage.

## Look

Outlined "sticker" UI: flat colours, thick ink outlines, hard offset shadows,
tilted hashtag chips. The building blocks are in `ui/Components.kt` and the
palette in `ui/Theme.kt`. Type is Be Vietnam Pro, bundled in `res/font` under
the SIL Open Font License (`licenses/BeVietnamPro-OFL.txt`).

## Build

```
./gradlew :app:assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest
```

Needs JDK 17+ and the Android SDK (platform 35). Point `local.properties` at it
with `sdk.dir=...` or open the project in Android Studio.

## Backend

Data lives in a Supabase project (Postgres, Auth, Storage); its URL and
publishable key are in `gradle.properties`. `supabase/schema.sql` is the schema
applied there. Access is enforced on the server with row level security:
members read a hashtag's files, only the uploader or the hashtag owner deletes
them, and password hashes are never readable by clients. Files are capped at
50 MB each and 1 GB per account (1,000 GB when `profiles.plus` is set).

`CloudRepositoryLiveTest` runs against the real project and is skipped unless
`HASHCLOUD_TEST_EMAIL_A`, `HASHCLOUD_TEST_EMAIL_B` (two confirmed
email/password users) and `HASHCLOUD_TEST_PASSWORD` are set.

## Sign-in setup

The app cannot sign anyone in until one of these is configured in Supabase
(Authentication → Sign In / Providers):

- **Google**: enable the Google provider with a Google Cloud *Web* OAuth client
  ID, and put the same ID in `GOOGLE_WEB_CLIENT_ID` in `gradle.properties`. The
  Google Cloud project also needs an *Android* OAuth client for the package
  `dev.realitech.hashcloud` and the signing certificate's SHA-1.
- **Guest**: turn on "Allow anonymous sign-ins". While `GOOGLE_WEB_CLIENT_ID`
  is blank the Sign in button asks for a name and creates a guest account.

## Not done yet

- **hashcloud+**: the subscribe button only shows a notice; there is no Play
  Billing. The quota is raised by setting `profiles.plus` in the database.
- **Terms / Privacy links**: placeholders in `ui/AppRoot.kt`.
