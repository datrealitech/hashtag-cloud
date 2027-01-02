<p align="center"><img src=".github/assets/banner.png" alt="Hash Cloud: share files with a hashtag"></p>

<p align="center">
  <b>English</b> · <a href="README.vi.md">Tiếng Việt</a> · <a href="https://datrealitech.github.io/hashtag-cloud/">Website</a> · <a href="DEVELOPMENT.md">Development guide</a>
</p>

<div align="center">

[![Android CI](https://github.com/datrealitech/hashtag-cloud/actions/workflows/android.yml/badge.svg)](https://github.com/datrealitech/hashtag-cloud/actions/workflows/android.yml)
[![Stars](https://img.shields.io/github/stars/datrealitech/hashtag-cloud?style=flat&logo=github&color=FFC93C&labelColor=1B1A3A)](https://github.com/datrealitech/hashtag-cloud/stargazers)
[![Last commit](https://img.shields.io/github/last-commit/datrealitech/hashtag-cloud?color=19B98A&labelColor=1B1A3A)](https://github.com/datrealitech/hashtag-cloud/commits)
[![License: MIT](https://img.shields.io/badge/License-MIT-FFC93C?labelColor=1B1A3A)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-2F3BD6?logo=android&logoColor=white&labelColor=1B1A3A)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-9147FF?logo=kotlin&logoColor=white&labelColor=1B1A3A)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-2F3BD6?logo=jetpackcompose&logoColor=white&labelColor=1B1A3A)
![Supabase](https://img.shields.io/badge/Supabase-Postgres%20%2B%20Storage-19B98A?logo=supabase&logoColor=white&labelColor=1B1A3A)

</div>

<div align="center">

[![Download for Android](https://img.shields.io/badge/Download-APK%201.0.0-2F3BD6?style=for-the-badge&logo=android&logoColor=white&labelColor=1B1A3A)](https://datrealitech.github.io/hashtag-cloud/hashcloud-1.0.0.apk)

</div>

**Hash Cloud** is a native Android app for sharing files through hashtags. Create `#dalat_2026`, drop in photos and documents, and everyone who joins the hashtag gets them. No folders to manage and no email addresses to collect.

## Screenshots

<table>
  <tr>
    <td align="center" width="25%"><img src=".github/assets/login.png" alt="Sign in"><br><sub><b>Sign in</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/home.png" alt="Your hashtags"><br><sub><b>Your hashtags</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/hashtag.png" alt="Files in a hashtag"><br><sub><b>Files in a hashtag</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/preview.png" alt="In-app preview"><br><sub><b>In-app preview</b></sub></td>
  </tr>
  <tr>
    <td align="center" width="25%"><img src=".github/assets/members.png" alt="Members"><br><sub><b>Members</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/qr.png" alt="QR invite"><br><sub><b>QR invite</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/join.png" alt="Join"><br><sub><b>Join</b></sub></td>
    <td align="center" width="25%"><img src=".github/assets/profile.png" alt="Profile"><br><sub><b>Profile</b></sub></td>
  </tr>
</table>

<sub>Captured from the app running on an Android emulator, with sample data.</sub>

## Features

| | |
|---|---|
| **Hashtags as shared spaces** | Create one, or join by name, invite link or QR code. |
| **Join passwords** | Protect a hashtag with a password; repeated wrong guesses are blocked by the server. |
| **Any file type** | Up to 50 MB per file and 1 GB per account. |
| **In-app preview** | Images with zoom, PDF, video, audio and text. |
| **Find files fast** | Search that ignores accents ("cau dat" finds "Cầu Đất"), filters by type, and sorting. |
| **Share from any app** | Send files from the gallery or a chat app straight into a hashtag. |
| **New-file notifications** | The app checks for new files in the background about every 15 minutes. |
| **Personal Storage** | A private space only you can see. |
| **Safety tools** | Report files, block people, remove members, delete your account and all your files. |
| **English and Vietnamese** | Follows the phone's language. |

## Install

Download [`hashcloud-1.0.0.apk`](https://datrealitech.github.io/hashtag-cloud/hashcloud-1.0.0.apk) on a phone with Android 8.0 or later, open it, and allow installing from that source if asked.

<sub>SHA-256: `a0f2de4132ea2b4de17de8f21a3d8b421b15f42c2a48952585c6f0ca6567797b`</sub>

## Build from source

You need JDK 17+ and the Android SDK (platform 36).

```bash
git clone https://github.com/datrealitech/hashtag-cloud.git
cd hashtag-cloud
./gradlew :app:assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

Every push is also built on [GitHub Actions](https://github.com/datrealitech/hashtag-cloud/actions/workflows/android.yml), with the debug APK attached to the run. Connecting your own backend and Google sign-in is covered in the [development guide](DEVELOPMENT.md).

## How it works

```mermaid
flowchart LR
  subgraph App["Android app · Kotlin"]
    UI["Compose UI"] --> VM["AppViewModel"] --> Repo["CloudRepository"]
    Worker["WorkManager check"] --> Repo
  end
  Repo --> API["SupabaseApi"]
  subgraph Supabase
    Auth["Auth"]
    DB[("Postgres<br>row level security")]
    Files["Storage"]
  end
  API --> Auth
  API --> DB
  API --> Files
  Invite["Invite page<br>GitHub Pages"] -. "hashcloud://join" .-> UI
```

Who can read, add or delete a file is decided on the server with Postgres row level security, not in the app. Join passwords are stored only as bcrypt hashes that no client can read.

## Roadmap

- [x] Guest accounts, hashtags, join passwords, invite links and QR codes
- [x] In-app preview, search, notifications, reporting and blocking
- [ ] Google sign-in (built in, waiting for configuration)
- [ ] Google Play release
- [ ] Instant push notifications
- [ ] hashcloud+ with 1,000 GB

## Star history

If Hash Cloud is useful to you, a star helps other people find it.

<a href="https://star-history.com/#datrealitech/hashtag-cloud&Date">
  <img src="https://api.star-history.com/svg?repos=datrealitech/hashtag-cloud&type=Date" alt="Star history chart" width="640">
</a>

## Contact

Built by REALITECH COMPANY LIMITED · [dat@realitech.dev](mailto:dat@realitech.dev) · [Terms](https://datrealitech.github.io/hashtag-cloud/terms.html) · [Privacy](https://datrealitech.github.io/hashtag-cloud/privacy.html)

## License

Released under the [MIT License](LICENSE). The bundled Be Vietnam Pro typeface is under the [SIL Open Font License](licenses/BeVietnamPro-OFL.txt).
