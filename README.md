<div align="center">

# Intent Pay

**Native privacy-first Android expense tracker that intercepts bank SMS alerts offline to classify transactions and curb impulse spending.**

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.8+-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-Material_3-3DDC84?logo=android&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Room DB](https://img.shields.io/badge/Room_DB-SQLite-003B57?logo=sqlite&logoColor=white)](https://developer.android.com/training/data-storage/room)
[![Android SDK](https://img.shields.io/badge/Android_SDK-API_24+-3DDC84?logo=android&logoColor=white)](https://developer.android.com)

[Report Bug](https://github.com/Justinvcj/Intent_Pay/issues) · [Request Feature](https://github.com/Justinvcj/Intent_Pay/issues)

</div>

---

```
┌──────────────────┐      ┌────────────────────────┐      ┌───────────────────────┐
│ Incoming Bank    │ ───► │ Android Broadcast      │ ───► │ Local Deterministic   │
│ SMS Notification │      │ Receiver (Zero Cloud)  │      │ Regex Parsing Engine  │
└──────────────────┘      └────────────────────────┘      └───────────┬───────────┘
                                                                      │
┌──────────────────┐      ┌────────────────────────┐                  ▼
│ Jetpack Compose  │ ◄─── │ Room SQLite Database   │ ◄─── ┌───────────────────────┐
│ Compose UI      │      │ & Budget Table Entity  │      │ High-Value Reflection │
└──────────────────┘      └────────────────────────┘      │ Behavioral Friction UI│
                                                          └───────────────────────┘
```

> Existing personal budget apps rely on delayed cloud bank syncing and passive tracking, failing to intervene at the critical moment of purchase.
> Intent Pay operates 100% offline, intercepting bank SMS transaction alerts in real time through native Android broadcast receivers and introducing deliberate reflection friction overlays on high-value purchases.

---

## Features

- **100% Offline Privacy** — Stores and processes all financial transaction data on device without cloud telemetry or external network calls.
- **Zero-Latency SMS Interception** — Listens for incoming banking SMS notifications instantly using native Android `BroadcastReceivers` (`SmsReceiver.kt`).
- **Deterministic Expense Classifier** — Extracts transaction amounts, merchant names, and categories with local regex rules (`KeywordRuleMatcher.kt`).
- **Behavioral Reflection Overlay** — Displays an immediate friction modal (`ReflectionActivity.kt`) on high-value purchases to prevent impulse spending.
- **Dark-first Compose UI** — One neutral ramp plus a single sage accent, flat grouped surfaces and the Apple type scale (`ui/theme`, `ui/components/AppComponents.kt`). A small sage dot marks every payment the app caught on its own.
- **Budget alerts** — A notification at 50%, 80% and 100% of the monthly budget and when the daily limit is reached, each once per period (`data/alerts`). Can be switched off in Settings.
- **Custom categories** — Create, rename, recolour and delete your own categories (Settings, Custom categories). They work everywhere the built-in ones do: pickers, merchant memory, Analytics and exports.
- **Merchant rules** — Review what the app learned about each merchant, change its category (optionally re-filing past payments), add a rule by hand or forget one (Settings, Merchant rules; `ui/rules`, `data/rules`).
- **Insights** — A tab that turns the payment list into answers: where the month is heading and what you can spend per day, this week and this month against before, spending by day of the week, top merchants, what changed by category, and how often you note a reason (`data/insights`, all computed on the phone).
- **Google Sheets & CSV Export** — Supports periodic background synchronization and manual spreadsheet export via Android WorkManager.

---

## How It Works

```mermaid
graph TD
    A[Incoming Bank SMS Alert] --> B[SmsReceiver: BroadcastReceiver]
    B --> C[SmsParser: Regex Engine]
    C --> D{High-Value Transaction?}
    D -->|Yes| E[ReflectionActivity: Intent Friction Dialog]
    D -->|No| F[Direct Transaction Insertion]
    E -->|User Confirms / Reflects| F
    F --> G[(Room SQLite Database)]
    G --> H[Jetpack Compose Dashboard & Spending Rings]
```

---

## Android Permissions

Intent Pay requires the following explicit permissions for offline transaction detection:

| Permission | Purpose |
|---|---|
| `android.permission.RECEIVE_SMS` | Intercept incoming bank transaction SMS messages in real time |
| `android.permission.READ_SMS` | Historical transaction import during initial onboarding |
| `android.permission.POST_NOTIFICATIONS` | Send budget alerts and high-value reflection prompts |
| `android.permission.BIND_ACCESSIBILITY_SERVICE` | Optional UPI payment screen detection |

---

## Quick Start

### Prerequisites

| Requirement | Version | Notes |
|---|---|---|
| [Android Studio](https://developer.android.com/studio) | Flamingo (2022.2.1)+ | Official Android IDE |
| [JDK](https://adoptium.net/) | 17+ | Java Development Kit |
| [Android SDK](https://developer.android.com/about/versions) | API 24+ (Android 7.0+) | Minimum SDK target |

### Installation & Build

1. Clone the repository:
   ```bash
   git clone https://github.com/Justinvcj/Intent_Pay.git
   cd Intent_Pay
   ```

2. Open the project in **Android Studio**.

3. Build debug APK using Gradle:
   ```bash
   ./gradlew assembleDebug
   ```

4. Install on a connected physical Android device or emulator with SMS capabilities.

### Release signing

Release builds read signing credentials from environment variables (nothing is stored in the repo):

- `KEYSTORE_PATH`: path to the release keystore file
- `KEYSTORE_PWD`: keystore password
- `KEY_ALIAS`: key alias inside the keystore
- `KEY_PWD`: key password

If `KEYSTORE_PATH` is unset or the file does not exist, `assembleRelease` falls back to debug signing.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin |
| UI Framework | Jetpack Compose, Material Design 3, Apple-style design system (dark first) |
| Local Storage | Android Room Database, SQLite, Android DataStore |
| Background Processing | Android WorkManager, Kotlin Coroutines, StateFlow |
| Build System | Gradle Kotlin DSL (`build.gradle.kts`) |

---

## Contributing

Contributions are welcome. Please open an issue first to discuss what you would like to change.

1. Fork the Project
2. Create your Feature Branch (`git checkout -b feat/IntentFeature`)
3. Commit your Changes (`git commit -m 'feat: add intent feature'`)
4. Push to the Branch (`git push origin feat/IntentFeature`)
5. Open a Pull Request

---

## License

Distributed under the MIT License. See [LICENSE](LICENSE) for details.
