<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="assets/wordmark-dark.svg">
    <source media="(prefers-color-scheme: light)" srcset="assets/wordmark-light.svg">
    <img src="assets/wordmark-dark.svg" alt="HisabKitab" width="320">
  </picture>
</p>

<p align="center">
  <strong>Every rupee lent, owed, and spent.</strong><br>
  Offline-first personal ledger for Android with account-scoped cloud sync.
</p>

<p align="center">
  <a href="#what-it-does">What it does</a> ·
  <a href="#cloud-sync">Cloud sync</a> ·
  <a href="#backups">Backups</a> ·
  <a href="#build">Build</a> ·
  <a href="public/index.html">Product page</a>
</p>

<p align="center">
  <img alt="Platform Android" src="https://img.shields.io/badge/Android-Jetpack%20Compose-2F80ED?style=flat-square&logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-Room%20%2B%20DataStore-7F52FF?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Sync" src="https://img.shields.io/badge/Sync-Rust%20Backend-30D158?style=flat-square">
  <img alt="Offline-first" src="https://img.shields.io/badge/Offline--first-SQLite-6D7077?style=flat-square">
</p>

<p align="center">
  <img src="assets/hero-preview.png" alt="HisabKitab dark-mode ledger overview showing net balance, money lent, money owed, monthly spending, and recent entries" width="100%">
</p>

## Every rupee, accounted for

You shouldn't have to dig through chat threads, notes, or spreadsheets to remember who owes you, what you owe, or when your next EMI is due.

HisabKitab is an offline-first Android ledger built with Jetpack Compose and Room. Start immediately as a guest on your device, or sign in to sync your personal ledger across devices via the Rust `HisabKitab-backend`.

## What it does

| Surface | What it gives you | Tab |
| :--- | :--- | :--- |
| **Home** | Monthly net balance, money lent vs. owed, recent activity, and quick entry. | `Home` |
| **People & Debts** | Track `they_owe` and `i_owe` entries with pending/confirmed status, UPI IDs, and debt simplification. | `People` |
| **Split Groups** | Shared group ledgers (trips, dinners) with member splits and item-level tracking. | `People` |
| **Spending** | Categorized expenses (`Food`, `Groceries`, `Transport`, `Rent`, `Subscriptions`, `EMI`, `Shopping`, `Other`) with a custom month start day. | `Spending` |
| **Bills & EMI** | Recurring subscriptions (active or paused) and EMI loan schedules with principal, interest rate, tenure, and paid instalments. | `Bills` |
| **Settings** | Account sign-in, manual sync, guest import, AMOLED Dark / Light themes, hide-amounts privacy mode, and reduced motion. | `Settings` |

## Cloud sync

HisabKitab keeps guest data and signed-in accounts strictly isolated:

- **Account-scoped databases** — Guest mode and each signed-in account open separate Room SQLite databases (`HisabDatabase`).
- **Explicit guest import** — Signing in never silently uploads guest entries; you can copy guest entries into your account once from Settings when you choose.
- **Revision-based sync** — `LedgerSync` pulls and pushes changes by revision against `/api/v1/cloud/sync/pull` and `/api/v1/cloud/sync/push` on `https://hisabkitab.env.pm/api/v1/`, prompting you if two devices edit the same entry.

## Backups

Your ledger is never locked inside a single device or server:

- **JSON Backup & Restore** — Export your full ledger and preferences to a local `.json` file and preview before restoring (`BackupManager`).
- **CSV Export** — Generate a clean CSV covering people, debts, expenses, subscriptions, loans, and split groups.

## Build

Set `ANDROID_HOME` to your Android SDK path and run with Gradle 9.3.1+:

```sh
export ANDROID_HOME=~/Android/Sdk
gradle testDebugUnitTest
gradle assembleDebug
```

## Product page

A standalone static landing page is available at [`public/index.html`](public/index.html).
