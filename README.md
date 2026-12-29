<p align="center">
  <img src="docs/assets/hero-banner.svg" alt="Hisab Kitab banner — Every rupee lent, owed, and spent." width="100%">
</p>

<h1 align="center">Hisab Kitab</h1>

<p align="center">
  <strong>Every rupee lent, owed, and spent.</strong><br>
  An offline-first ledger for Android — debts, split bills, spending, subscriptions, and EMIs in one place.
</p>

<p align="center">
  <a href="https://github.com/Anujbr00/Hisab-Kitab/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Anujbr00/Hisab-Kitab?style=flat-square&label=release&color=2F80ED"></a>
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-2F80ED?style=flat-square&logo=android&logoColor=white">
  <img alt="Kotlin 2.4.21" src="https://img.shields.io/badge/Kotlin-2.4.21-161B22?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack-Compose-161B22?style=flat-square&logo=jetpackcompose&logoColor=white">
  <img alt="Offline-first" src="https://img.shields.io/badge/Offline--first-SQLite-161B22?style=flat-square">
  <img alt="MIT License" src="https://img.shields.io/badge/License-MIT-161B22?style=flat-square">
</p>

<p align="center">
  <a href="https://github.com/Anujbr00/Hisab-Kitab/releases/latest"><img alt="Download the latest APK" src="https://img.shields.io/badge/Download-APK-2F80ED?style=for-the-badge&logo=android&logoColor=white"></a>
</p>

## The problem

Chat threads, notes, and spreadsheets are fine until you need to remember who owes what, which trip dinner is still unsettled, or when the next EMI leaves your account. Hisab Kitab keeps that whole picture in one place on Android — and works even when you are offline.

## Screenshots

<p align="center"><sub>Real screens from the Android app in dark mode, filled with sample data.</sub></p>

<table>
  <tr>
    <td align="center" width="33%" valign="top">
      <img src="docs/assets/screen-home.png" alt="Hisab Kitab Home screen with net balance, daily spending chart, and recent entries" width="100%"><br>
      <sub><b>Home</b> · balances, spending, recent entries</sub>
    </td>
    <td align="center" width="33%" valign="top">
      <img src="docs/assets/screen-people.png" alt="Hisab Kitab People screen showing Sanjay, Priya, and the Goa Trip split group" width="100%"><br>
      <sub><b>People</b> · debts, repayments, split groups</sub>
    </td>
    <td align="center" width="33%" valign="top">
      <img src="docs/assets/screen-spending.png" alt="Hisab Kitab Spending screen with monthly trend and category pie chart" width="100%"><br>
      <sub><b>Spending</b> · trends and category breakdowns</sub>
    </td>
  </tr>
  <tr>
    <td align="center" width="33%" valign="top">
      <img src="docs/assets/screen-group.png" alt="Hisab Kitab split group screen for Goa Trip showing a beach dinner expense" width="100%"><br>
      <sub><b>Split groups</b> · trip expenses and settle up</sub>
    </td>
    <td align="center" width="33%" valign="top">
      <img src="docs/assets/screen-bills.png" alt="Hisab Kitab Bills and EMIs screen showing a Netflix subscription and actions" width="100%"><br>
      <sub><b>Bills &amp; EMIs</b> · subscriptions and loan schedules</sub>
    </td>
    <td align="center" width="33%" valign="top">
      <img src="docs/assets/screen-settings.png" alt="Hisab Kitab Settings screen with language, currency, reminders, and privacy controls" width="100%"><br>
      <sub><b>Settings</b> · preferences, privacy, and backups</sub>
    </td>
  </tr>
</table>

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      📒 <strong>Offline-first ledger</strong><br>
      Start as a guest and save your ledger to a local Room database. No account required.
    </td>
    <td width="50%" valign="top">
      👥 <strong>People &amp; debts</strong><br>
      Track who owes whom, pending and confirmed entries, repayments, UPI IDs, and payment reminder cards.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      🧾 <strong>Split bill groups</strong><br>
      Flatmates, friends, trips, or couples. Split equally or by item, then settle up.
    </td>
    <td width="50%" valign="top">
      📊 <strong>Spending insights</strong><br>
      Monthly trends, category breakdowns, custom month start, and INR, USD, EUR, or GBP.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      🔁 <strong>Bills &amp; EMIs</strong><br>
      Subscriptions with pause or skip, plus EMI loans with interest, tenure, and repayment schedules.
    </td>
    <td width="50%" valign="top">
      🔒 <strong>Privacy controls</strong><br>
      PIN and biometric app lock, hide amounts, reduced motion, and English or Hindi.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      ☁️ <strong>Optional account sync</strong><br>
      Sign in to sync an account-scoped ledger, connect by ID, email, or QR, and share debts and settlements.
    </td>
    <td width="50%" valign="top">
      💾 <strong>Backups &amp; import</strong><br>
      JSON backups (plain or AES-GCM password-protected), merge or replace preview, CSV export, and Khatabook import.
    </td>
  </tr>
</table>

## How it works

1. **Start on your device** — Set a display name and begin with a local guest ledger. Guest data lives in its own database and is never uploaded unless you explicitly import it after signing in.
2. **Log what you owe, spend, and renew** — Add an expense or IOU, split a group bill, or set up a subscription or EMI. Home keeps your net balance, daily spending, recent entries, and upcoming payments in view.
3. **Back up or opt in to sync** — Export a JSON or CSV backup any time, lock the app with a PIN or biometrics, or sign in to sync across devices and share debts with people you connect with.

## Privacy & data

- **Local first.** Guest entries live in a Room SQLite database on your device (`hisabkitab.db`). Each signed-in account gets its own database (`hisabkitab-account-<id>.db`), and guest data is copied into an account only when you confirm it.
- **Backups are files you own.** JSON backups are saved to a local file you choose and stay local unless you share them. Password-protected backups use AES-GCM with a PBKDF2-derived key. CSV exports and reminder card images are generated on your device too.
- **Limited network access.** The app contacts the configured Hisab Kitab API (`HISABKITAB_API_URL`, under `/api/v1/...`) for accounts and sync, `api.github.com` for the in-app release update check, and `desktop.khatabook.com` only when you open Khatabook import in a restricted WebView. Public source defaults to `HISABKITAB_API_URL=unconfigured`; official release builds are wired to the maintainer's backend.
- **What sync sends.** When you are signed in, ledger rows and account data are sent to the configured backend (avatar photo paths are excluded from sync). Shared debts, settlements, and connections are visible to the people you connect with.
- **System backup.** Android cloud backup and device transfer exclude local DataStore preferences (`datastore/hisabkitab_prefs.preferences_pb`); database files otherwise follow Android's backup rules, which you can turn off for the app in system settings.
- **Permissions.** Internet, biometrics, notifications, and camera (QR scanning and profile photos) are requested only for their features.

## Tech stack

**Android app**

<p>
  <img alt="Kotlin 2.4.21" src="https://img.shields.io/badge/Kotlin-2.4.21-161B22?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose BOM 2026.06.01" src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.06.01-161B22?style=flat-square&logo=jetpackcompose&logoColor=white">
  <img alt="Material 3" src="https://img.shields.io/badge/Material-3-161B22?style=flat-square">
  <img alt="Room 2.7.0" src="https://img.shields.io/badge/Room-2.7.0-161B22?style=flat-square">
  <img alt="DataStore 1.1.7" src="https://img.shields.io/badge/DataStore-1.1.7-161B22?style=flat-square">
  <img alt="Coroutines 1.10.2" src="https://img.shields.io/badge/Coroutines-1.10.2-161B22?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="OkHttp 4.10.0" src="https://img.shields.io/badge/OkHttp-4.10.0-161B22?style=flat-square">
  <img alt="WorkManager 2.10.0" src="https://img.shields.io/badge/WorkManager-2.10.0-161B22?style=flat-square">
  <img alt="CameraX 1.5.0" src="https://img.shields.io/badge/CameraX-1.5.0-161B22?style=flat-square">
  <img alt="ZXing 3.5.3" src="https://img.shields.io/badge/ZXing-3.5.3-161B22?style=flat-square">
  <img alt="Coil 2.7.0" src="https://img.shields.io/badge/Coil-2.7.0-161B22?style=flat-square&logo=android&logoColor=white">
  <img alt="Gradle 9.3.1" src="https://img.shields.io/badge/Gradle-9.3.1-161B22?style=flat-square&logo=gradle&logoColor=white">
  <img alt="Android Gradle Plugin 9.1.1" src="https://img.shields.io/badge/AGP-9.1.1-161B22?style=flat-square">
  <img alt="JDK 17" src="https://img.shields.io/badge/JDK-17-161B22?style=flat-square">
  <img alt="Tests: JUnit 4 and Robolectric 4.16.1" src="https://img.shields.io/badge/Tests-JUnit%204%20%2B%20Robolectric%204.16.1-161B22?style=flat-square">
</p>

**Backend**

The companion [HisabKitab-backend](https://github.com/Anujbr00/HisabKitab-backend) repository provides the optional account and sync API in Rust, Axum, Tokio, and SQLite.

## Install &amp; build

<details>
<summary><strong>Download, install, and build from source</strong></summary>

<br>

**Install the Android app**

1. Download the latest APK from [Releases](https://github.com/Anujbr00/Hisab-Kitab/releases/latest). If you are unsure which build your phone needs, pick the `universal` APK.
2. Optionally verify the download against `SHA256SUMS.txt` from the same release.
3. Open the APK on an Android 7.0 (API 24) or newer device and allow installs from your browser or file manager when prompted.

**Build and test locally**

Requirements: JDK 17, the Android SDK with API 37 installed, and a device or emulator on Android 7.0+. The Gradle wrapper is included (Gradle 9.3.1).

```bash
git clone https://github.com/Anujbr00/Hisab-Kitab.git
cd Hisab-Kitab
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

Debug APKs are split by ABI under `app/build/outputs/apk/debug/`; use `app-universal-debug.apk` to install on any device. You can also point the build at your SDK with a local, git-ignored `local.properties` file (`sdk.dir=/path/to/Android/Sdk`).

**Optional backend configuration**

Account sign-in, sync, and shared debts need a Hisab Kitab API. Copy `.env.example` to `.env` and set `HISABKITAB_API_URL` to your API base URL before building. Leaving `HISABKITAB_API_URL=unconfigured` builds the app in local-only mode.

</details>

## Roadmap

No public roadmap has been published yet, and the [issue tracker](https://github.com/Anujbr00/Hisab-Kitab/issues) currently has no open issues. The app source contains no tracked `TODO` or `FIXME` markers, so there is no hidden backlog to point to. If you want to shape what comes next, open an issue describing the problem you want solved.

## Contributing

Contributions are welcome. Open an [issue](https://github.com/Anujbr00/Hisab-Kitab/issues) to report a bug or discuss a larger change before opening a pull request, keep each pull request focused, and run `./gradlew testDebugUnitTest` before submitting. There is no `CONTRIBUTING.md` yet.

## License

Hisab Kitab is released under the [MIT License](LICENSE). © 2026 Anujbr00.

<p align="center">
  <sub>Built with Kotlin and Jetpack Compose and Love · <a href="LICENSE">MIT License</a> · <a href="https://github.com/Anujbr00/Hisab-Kitab/releases/latest">Releases</a> · <a href="https://github.com/Anujbr00/Hisab-Kitab/issues">Issues</a> · <a href="https://github.com/Anujbr00/HisabKitab-backend">Backend</a></sub>
</p>
