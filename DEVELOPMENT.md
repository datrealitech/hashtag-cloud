# Development guide

How Hash Cloud is built, configured and operated. For an overview, see the [README](README.md).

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

Needs JDK 17+ and the Android SDK (platform 36). Point `local.properties` at it
with `sdk.dir=...` or open the project in Android Studio.

## Releases

The "Release check" workflow builds the shrunk release, signed with a throwaway
key, and runs `tools/device/smoke.py` on Android 8 and 16 with guest accounts it
deletes afterwards. Run it before publishing.

A real release needs the project's own key, which is not in the repository:

```
HASHCLOUD_KEYSTORE=/path/hashcloud-release.jks HASHCLOUD_KEYSTORE_PASSWORD=... \
  ./gradlew :app:assembleRelease :app:bundleRelease
```

Raise `versionCode` each time. The website serves the APK from `docs/`; replace it
there and update the file name and SHA-256 in `docs/index.html`, `docs/join.html`
and both READMEs. Without these variables the release is unsigned.
Losing the key means installed copies can no longer be updated.

## README screenshots

The "Screenshots" workflow runs the debug app on an emulator with sample data
and uploads the raw captures; it uses temporary guest accounts on the backend
and deletes them. Unpack its artifact and frame the pictures with
`python tools/screenshots/compose.py RAW_DIR` (needs Pillow).

## Backend

Data lives in a Supabase project (Postgres, Auth, Storage); its URL and
publishable key are in `gradle.properties`. `supabase/schema.sql` is the schema
applied there. Access is enforced on the server with row level security:
members read a hashtag's files, only the uploader or the hashtag owner deletes
them, and password hashes are never readable by clients. Files are capped at
50 MB each and 1 GB per account (1,000 GB when `profiles.plus` is set).

`CloudRepositoryLiveTest` runs against the real project and is skipped unless
`HASHCLOUD_TEST_EMAIL_A`, `HASHCLOUD_TEST_EMAIL_B` (two confirmed
email/password users) and `HASHCLOUD_TEST_PASSWORD` are set. The guest test
needs only `HASHCLOUD_TEST_GUESTS=1`; it creates two guests and deletes them.

A free Supabase project pauses after about a week without use; restore it from
the dashboard if the app cannot connect.

## Sign-in setup

Guest sign-in is on for the current project. Both ways are configured in
Supabase (Authentication → Sign In / Providers):

- **Google**: enable the Google provider with a Google Cloud *Web* OAuth client
  ID, and put the same ID in `GOOGLE_WEB_CLIENT_ID` in `gradle.properties`. The
  Google Cloud project also needs an *Android* OAuth client for the package
  `dev.realitech.hashcloud` and the signing certificate's SHA-1.
- **Guest**: turn on "Allow anonymous sign-ins". While `GOOGLE_WEB_CLIENT_ID`
  is blank the button reads "Continue as guest", asks for a name and creates a
  guest account. A guest exists only on that phone: signing out loses it.

## Notifications

There is no push server: a WorkManager job checks for new files about every 15
minutes while the user is signed in, and Android may delay it further. Instant
push would need a Firebase project. In debug builds, run the check at once with
`adb shell am broadcast -n dev.realitech.hashcloud/.CheckNowReceiver`.

## Store compliance

- **Reporting and blocking**: long-press a file to report it or block its
  uploader. Reports land in the `reports` table; review them in the Supabase
  dashboard and delete offending files there. Blocked people are listed in the
  profile screen.
- **Legal pages**: `docs/` holds the Terms of Use, Privacy Policy and the
  account deletion page required by Google Play, plus the invite page. GitHub
  Pages serves the folder at the `LEGAL_BASE_URL` set in `gradle.properties`.
- **Account deletion**: in the app under Profile, or through
  `docs/delete-account.html`, which files a row in `deletion_requests` for the
  operator to verify and carry out.
- **Target API**: 36.

## Not done yet

- **hashcloud+**: hidden behind `PLUS_ENABLED=false` in `gradle.properties`
  until Play Billing exists. The quota is raised by setting `profiles.plus` in
  the database.
