# IntentPay: complete project description

Everything in this document was checked against the code on `main` (December 2026). Where something is not built, not verifiable, or has a known flaw, it says so. The older `PROJECT_STATUS.md` and the later sections of `ARCHITECTURE.md` describe an earlier state and a larger vision; this document is the current truth.

---

## 1. The one-paragraph version

IntentPay is an offline, privacy-first Android app for people who pay with UPI in India. It notices payments on its own (from bank SMS, from UPI-app notifications, and from the payment screen itself), files each one under a category using a small memory of merchants it has learned, and, when a payment is large, stops the person for a moment to ask the one question a ledger never asks: **what was this for?** Everything is stored on the phone. Nothing is sent anywhere unless the person turns on Google Sheets sync or exports a file. The app is written in Kotlin with Jetpack Compose, looks like an Apple-style dark-first app with one sage-green accent, and has no accounts, no ads and no analytics.

---

## 2. Why it exists

### 2.1 The problem
Expense trackers fail for one reason: they ask people to log spending, and people stop. Bank apps show amounts without reasons. Spreadsheets need discipline. UPI makes spending frictionless, which is exactly why money disappears without a trace.

### 2.2 The bet
Two ideas, combined:
1. **Capture should be passive.** The phone already receives a message or notification the moment money moves. Read it, with the person's permission, and the log writes itself.
2. **The valuable part is the reason, not the amount.** A list of amounts is a bank statement. A list of reasons ("rent", "dinner with Asha", "phone repair") is a record of intent. So the app adds a small, well-timed moment of friction on large payments to capture the reason while it is still fresh.

### 2.3 Who it is for
Individuals in India who use GPay, PhonePe, Paytm or BHIM, receive bank SMS alerts, and want to understand their own spending without handing their data to a service.

### 2.4 Principles
- **Offline by default.** The database lives on the device. There is no backend.
- **Privacy over convenience.** Backup is disabled. Cleartext network traffic is blocked. No analytics or crash reporting SDKs.
- **Quiet design.** One neutral palette and one accent. Colour is used for meaning. The interface should feel like a system app.
- **Honest copy.** Plain sentence case, no emoji in the interface, no exclamation marks, no hype.
- **Every channel optional.** SMS, notification access and accessibility are each independent, and manual entry always works.

### 2.5 Non-goals
It is not a bank, not a payment app (it can hand off to one), not a multi-user product, and not a budgeting engine with forecasts. It does not read balances, move money, or talk to banks.

---

## 3. A payment's journey, end to end

1. **A bank SMS arrives**, for example "Rs.450.00 debited from A/c XX1234 on 01-12-26 to VPA zomato@ybl (UPI Ref 223456789012)". Android delivers it to `SmsReceiver`.
2. `SmsParser` decides whether it is a payment (it looks for debit and credit words, then an amount after Rs, INR or the rupee sign), extracts the amount, the UPI reference number and the merchant, and says whether it is income.
3. `UnifiedTransactionDetector` takes over. It asks `MerchantMemory` for a category (cache, then the rules table, then built-in keyword rules), builds a `TransactionEntity`, marks it `needsReview` if the category is unknown and it is an expense, and inserts it through `TransactionRepository.deduplicateAndInsert`, which refuses to create a second row for the same payment seen by another channel within two minutes.
4. The detector compares the amount with the person's **reflection threshold** (default ₹200). Above it, the receiver opens `ReflectionActivity`, a bottom sheet showing the amount and asking "What was this for?" with category chips.
5. The person taps **Save** (purpose and category stored, the merchant is remembered for next time, a sync is queued) or **Skip for now** (the payment stays in Pending review).
6. The payment appears immediately on **Summary**, **History** and **Analytics**, marked with a small sage dot because the app caught it on its own.
7. At 9 PM by default, a daily reminder notification says how many payments still need a category.

The same pipeline runs for a notification from a UPI app, and the accessibility service has its own route (section 5.4).

---

## 4. The screens

All screens are Jetpack Compose, dark first with a matching light theme. A reference set of screenshots of every screen, in dark, light and 200% text size, is in the local `ui screens` folder.

### 4.1 Launch
- **System splash (Android 12+):** the launcher icon on the window background.
- **In-app splash:** the logo tile fades and scales in for about one second.
- Then either onboarding (first run only) or the main app. The onboarding flag is the single value kept in DataStore.

### 4.2 Onboarding (4 pages)
1. "Know why you spent it": the idea.
2. "Payments logged as they happen": with a sample row showing the sage "detected" dot.
3. "Stays on this phone": the privacy promise.
4. "Turn on detection": three rows (SMS access, Notification access, Accessibility), each with an Enable button that either asks for the runtime permission or opens the right system settings page, and shows "On" once granted. Every channel is optional. A Skip button is available on the first three pages.

### 4.3 Summary (home tab)
- Title is the current month ("December 2026").
- **Hero figure:** "Spent this month" in large type, with a thin progress line and "₹X left of ₹Y". Over budget, the line and text turn the error colour and read "₹X over ₹Y budget".
- **Pending review card** (only when needed): "N payments need a category", tapping opens Pending review.
- **Today** card: spending so far today.
- **Recent payments:** a grouped list. Each row has an initial avatar, merchant name (title-cased for display), the sage dot if auto-detected, "Category · date, time" (or the purpose if the person wrote one, or "Income"), and the amount with a sign. Income is shown in the accent colour with a plus.
- A floating **+** button opens Add payment.
- Empty state: "No payments yet. Add one with the plus button, or turn on detection in Settings."

### 4.4 Analytics (tab)
- Month label and the total of **categorised** spending (the label says so, because uncategorised payments are excluded here and included on Summary).
- A **spending ring** (custom canvas, animated sweep) with the top category and its share in the centre.
- "By category" list: a coloured dot, name, amount and percentage, sorted largest first.

### 4.5 History (tab)
Every payment ever recorded, grouped by month with sticky month headers, in the same row design as Summary.

### 4.6 Settings (tab)
- **Budget limits:** monthly budget, daily soft limit, reflection threshold (all in ₹, editable inline), a **Budget alerts** switch, and a Save button.
- **Categories:** a row showing how many custom categories exist, opening the Categories screen (4.12), and a **Merchant rules** row showing how many merchants the app has learned, opening the Merchant rules screen (4.14).
- **Detection:** live status of SMS, notification access and accessibility ("On" or "Off"), each tapping through to the grant flow.
- **Reminders:** the daily reminder time (default 9:00 PM) with a time picker; changing it reschedules the reminder immediately.
- **Google Sheets sync:** a spreadsheet ID field, and Sign in with Google / Signed in / Sign out.
- **Data export:** Export to CSV and Export to JSON, using the system "save as" picker.
- At very large text sizes the label and value stack so nothing is pushed off screen.

### 4.7 Add payment
A form for payments the app did not see: amount, merchant, UPI ID, "what is it for" (required), and a category chip set. Buttons: **Scan QR code** (fills the form from a UPI QR) and **Pay with UPI app** (builds a `upi://pay` link and hands off to an installed UPI app).

### 4.8 QR scanner
CameraX preview with an ML Kit barcode analyzer. When it reads a `upi://pay` code it fills the payee ID, name and amount; anything else shows "That is not a UPI QR code". Camera permission is requested when needed.

### 4.9 Pending review
Every payment flagged `needsReview`, as cards with the merchant, how it was detected ("Detected from SMS", "Caught when you paid", "Added by hand", or "Detected from GPay"), the amount, and a scrolling row of category chips. Tapping one categorises the payment and teaches the merchant memory.

### 4.10 Reflection sheet
The friction moment. A bottom sheet: "Large payment", the amount in large type, "Take a moment to note what this is for.", an optional text field, category chips (everything except Uncategorized), **Save** and **Skip for now**.

### 4.13 Insights (tab)
The fifth tab. Everything is computed on the phone from the payment list and the monthly budget by `InsightsCalculator` (pure Kotlin, unit tested), so nothing leaves the device. Sections, top to bottom:
- **Pace:** "Projected for <month>" in large type (month spend divided by days elapsed, times days in the month; it starts on the third day, before that the screen says "Spent so far" and explains), whether that is over or under the budget, and "You can spend about ₹N a day for the rest of the month" (what is left of the budget over the days remaining including today). If the budget is already used up it says so.
- **Compared with before:** the last 7 days against the 7 days before, and this month so far against the same days last month, each as a plain sentence ("12% more than ...", "About the same as ...") coloured by direction, or a note when there is nothing to compare against.
- **By day of the week:** seven bars for the last 8 weeks with the busiest day highlighted in the accent colour and named in a caption; the chart has a spoken description.
- **Top merchants this month:** up to five, grouped by the normalised merchant name, with payment counts.
- **What changed:** up to three categories that moved most against the same point last month, with their colours and the signed change. Custom categories are included.
- **Your habits:** how many of this month's payments have a reason written ("6 of 11"), how many were caught automatically, the biggest payment, and income this month when there is any.
- Not enough data shows an explanation instead. Rows stack their figure under the text at large text sizes. Dates and weeks follow the phone's time zone, and Monday is the first day.

### 4.12 Categories
Reached from Settings. Lists the person's own categories (colour dot and name; tap to edit), an **Add category** button, and the built-in categories read-only. The editor is a dialog with a name field (up to 24 characters, no duplicates of built-in or existing names, case-insensitive) and ten muted colour swatches; editing also offers Delete, which asks first and says how many payments will move back to Pending review.

### 4.14 Merchant rules
Reached from Settings. The app files a payment by remembering its merchant (`MerchantMemory`); this screen lets the person see and correct what it learned. A short intro, an **Add rule** button, a **Search merchants** field and three filter chips (**All**, **Taught by you**, **Guessed**, wrapping onto a second line at large text sizes) sit above a grouped list. Each row shows the merchant, "Taught by you" or "Guessed by the app" with how many times the rule was used, and the category as a colour dot and label; rows are ordered by use, then by name. Search ignores case, spacing and punctuation.
- **Editing:** tapping a row opens a dialog with the category chips (everything except Uncategorized) and, when the merchant has past expenses, an **Also update N past payments** switch (on by default). Saving points the rule at the new category, marks it as taught by the person, and, if the switch is on, re-files every past expense from that merchant and takes it out of Pending review. Income is never touched. A snackbar says how many payments moved.
- **Forget:** the dialog's **Forget** action asks first, then removes the rule. Past payments keep their category; the next payment from that merchant is guessed again from the built-in hints or left in Pending review.
- **Add rule:** a merchant name and a category. If a rule for that merchant already exists it is changed instead of replaced, so its usage history is kept. The same "also update past payments" switch applies.
- **How it works:** rules store only the normalised merchant key, so the displayed name comes from the most recent payment with that key. A rule added by hand with no matching payment yet shows the tidied key (for example "Chaipoint") until one arrives. The listing and the re-filing rules are pure Kotlin (`MerchantRuleLogic`, unit tested); `MerchantRuleRepository` applies them to Room and clears the memory cache after every change.

### 4.11 Payment-detected dialog
Shown by the accessibility channel over the payment app: "Payment detected", the amount and payee, a "What was this for" field, and **Later** / **Save**.

---

## 5. Detection channels in detail

Four ways a payment gets in. Each is independent.

### 5.1 Bank SMS (`SmsReceiver`, `SmsParser`)
- Triggered by the `SMS_RECEIVED` broadcast. Needs the runtime permissions `RECEIVE_SMS` and `READ_SMS`.
- A message counts as a payment if it contains debit or credit wording ("debited", "sent", "paid" or "credited", "received", "added") and an amount after `Rs`, `INR` or `₹` (Indian commas handled).
- **Amount:** the first number after the currency marker.
- **UPI reference:** a 12-digit number after "UPI Ref" (with or without "No").
- **Merchant:** the text after "to", stopping at a keyword (on, at, for, via, ref), an opening bracket, punctuation or the end of the line. A leading "VPA" is stripped. For credits with no "to", the sender after "by" or "from" is used.
- **Direction:** credit-only wording means income. One-time passwords and promotional messages are rejected.
- Work happens on a background coroutine with `goAsync()`, so the receiver is never blocked.

### 5.2 UPI-app notifications (`PaymentNotificationListener`, `NotificationParser`)
- Needs the user to grant Notification access in system settings.
- Only notifications from GPay, PhonePe, Paytm and BHIM are read.
- Parses the title and text; if no amount is found it retries with the expanded text, summary text and text lines (many apps put the amount only there).
- Merchants from notifications arrive in lower case and are title-cased for display.

### 5.3 Manual entry and QR
The Add payment form and the QR scanner (section 4.7 and 4.8). Manual entries are stored as `autoDetected = false`, so they carry no sage dot.

### 5.4 Accessibility ("catch it as you pay") (`UpiAccessibilityService`)
- Needs the user to enable the service in system settings. It listens only to the four UPI apps.
- While a UPI app is in front it scans on-screen text for a short string containing `₹` (the amount) and for "Paying …" or "To …" (the payee).
- When the person leaves the UPI app, it opens the payment-detected dialog, **but only if the app showed a success message** ("Payment successful", "Paid successfully" and similar) and no later failure or cancel message. Cancelled or failed payments and balance checks raise nothing. Once success is shown, the amount already captured is kept, so a cashback banner does not replace it. This logic is in `PaymentScreenTracker`, which is unit tested.
- **Remaining limitation:** it depends on the UPI apps' own wording, which can change with an app update.

### 5.5 De-duplication
One payment can be seen by SMS and by a notification. `deduplicateAndInsert` looks for an auto-detected row with the same amount within ±120 seconds, then treats it as the same payment if the UPI reference matches, or (when both sides have a merchant) the normalised merchant matches. If one side has no merchant, amount plus time window is enough. Two ₹100 chais from different merchants in the same minute are kept apart.

### 5.6 The reflection rule
Decided in one place, `UnifiedTransactionDetector`: an expense strictly above the threshold (default ₹200) returns `shouldReflect = true`, and the calling channel opens the sheet. Income never triggers it.

---

## 6. Categorisation

### 6.1 Categories
Food, Travel, Bills, Study, Shopping, Entertainment, Health, Luxury, Transfer, Other, and Uncategorized, plus **custom categories** the person creates. Payments and merchant rules store a category *key* (a built-in name such as FOOD, or CUSTOM_<id>), so renaming a custom category only changes how it is shown. A single catalog turns keys into labels and colours and lists the choices, and is provided to every screen, so custom categories appear in the reflection sheet, Add payment, Pending review, Summary, History and Analytics (ring and list) automatically. Deleting a custom category moves its payments back to Uncategorized (expenses return to Pending review, income is left alone) and forgets the merchants taught to it. Exports use the name the person sees. Each has a display name and a muted, earthy colour used only for ring segments and dots. (The enum also carries an emoji per category; the interface no longer shows them.)

### 6.2 Merchant memory (`MerchantMemory`)
A three-step lookup on a normalised merchant key (lower case, letters and digits only):
1. **In-memory cache.**
2. **Rules table** (`merchant_rules`): rules the person taught, or the app saved from earlier keyword matches. Each lookup bumps a usage counter.
3. **Built-in keyword rules** (`KeywordRules`): about 70 Indian merchant and word hints across eight categories (Zomato, Swiggy, Uber, Ola, IRCTC, Jio, Airtel, Amazon, Flipkart, Netflix, Apollo, and so on). Distinctive brands match anywhere in the name; short common words (vi, rent, gas, lab, spa, game, gym, mall, book, exam and similar) must be a complete word, so "Vivek Traders", "Rentsetu" and "Smallcase" are not guessed wrongly. A match is saved as a rule so it is instant next time.

Choosing a category on Pending review or the reflection sheet **teaches** the memory (`learn`), marked as user-created. Keys are normalised on write, so a rule always matches the next lookup. Database migrations repaired older rules saved un-normalised and merged duplicates (version 2 to 3), and cleared rules the app had derived from the old, looser keyword matching so they are re-derived correctly while rules the person taught are kept (version 3 to 4).

### 6.3 What stays Uncategorized
An expense with no match is flagged `needsReview` and appears in Pending review and the daily reminder. Income is never flagged.

---

## 7. Data model

A single Room database, `intentpay_database`, version 5. Upgrades run explicit migrations (2 to 3, 3 to 4, 4 to 5). A missing migration fails loudly rather than silently wiping the payment history; only a pre-release version 1 database and downgrades are rebuilt from scratch.

**`transactions`**: `id`, `amount`, `merchant`, `normalizedMerchant`, `dateMillis`, `purpose`, `categoryName`, `upiRefId`, `autoDetected`, `isIncome`, `source` (`SMS`, `UPI_INTERCEPT`, `MANUAL`, or the UPI app name), `needsReview`, `reminderCount`, `syncedWithDrive`.

**`merchant_rules`**: `id`, `merchantPattern` (unique), `categoryName`, `timesUsed`, `lastUsedMillis`, `createdByUser`.

**`custom_categories`**: `id`, `name` (unique), `colorHex`.

**`budget_config`** (a single row, id 1): `monthlyBudget`, `dailyLimit`, `reflectionThreshold`, `endOfDayReminderHour` (21), `endOfDayReminderMinute` (0), `enableThreeDayReminder`, `enableWeeklyReport`, `weeklyReportDay`, `googleDriveFolderId` (used as the spreadsheet ID), `exportTemplatePath` (unused), `budgetAlertsEnabled` (default on). The reminder time and the alerts switch are edited in Settings.

Defaults seeded on first launch: ₹10,000 monthly budget, ₹500 daily limit, ₹200 reflection threshold.

Queries are Kotlin Flows, so every screen updates live. Spend totals sum expenses only (`isIncome = 0`). Settings export reads the whole table.

**Other storage:** one DataStore preference (`is_onboarding_complete`). No files, no cloud.

---

## 8. Money logic and reminders

- **Summary month total** includes every expense this month, categorised or not. **Analytics** counts only categorised expenses, and says so.
- **Progress bar** is month spend divided by monthly budget, capped at 100%, red past it.
- **Daily reminder** (`ReminderWorker`): a 24-hour periodic job scheduled to first fire at the configured wall-clock time (9 PM by default, changeable in Settings, which reschedules it). If any payments are flagged `needsReview` it posts "Pending Transactions: You have N uncategorized transactions. Tap to review them." The notification icon is the single-colour brand mark.
- Fields exist for a three-day re-prompt and a weekly report; they are stored but not acted on yet.

---

### 8.1 Budget alerts
`BudgetAlertEngine` watches the payment list and the budget (not any one detection channel, so SMS, notifications, manual entry and the payment-detected dialog are all covered) and asks `BudgetAlerts`, a pure policy, what to announce:
- **Monthly:** 50%, 80% and 100% of the monthly budget, each once per calendar month. If several are crossed at once only the highest is announced. Notifications read "Halfway through your budget", "80% of your budget is spent" and "Over budget", with the amounts.
- **Daily:** once per day when spending today reaches the daily soft limit ("Daily limit reached").
- Counts expenses only. The first evaluation after installing records where things stand without alerting, so upgrading on top of existing spending does not produce a burst. What was already announced is kept in DataStore. If notifications are switched off the state is left alone, so an alert is not silently used up.
- The whole feature has a switch in Settings.

## 9. Export and sync

- **CSV and JSON export** (`ExportManager`): all transactions through the system "create document" picker. Both formats carry the category name the person sees (custom names included). CSV escapes quotes, commas and newlines and has the columns ID, Date, Amount, Merchant, Category, IsIncome, Source, Purpose, UPIRef.
- **Google Sheets sync** (`SyncWorker`, `GoogleSheetsService`): after a reflection is saved, a background job runs every six hours when online, and once after a reflection is saved (network required, exponential back-off). It appends every not-yet-synced transaction to the sheet's tab named "<year> Daily Exp" (creating the tab the first time if it is missing) with columns date, received, expense, purpose, blank, and a running-balance formula. It needs a Google account signed in and a spreadsheet ID in Settings. It does nothing if either is missing.

---

## 10. Design system

### 10.1 Principles
Apple HIG-style, dark first with light at parity. One neutral ramp, one accent, flat grouped surfaces with a half-point hairline, no shadows, no gradients, no glows, 4 dp spacing grid, sentence-case copy, tabular figures for money.

### 10.2 Palette
| Role | Dark | Light |
|---|---|---|
| Background | `#000000` | `#F4F4F2` |
| Surface (cards) | `#1C1C1E` | `#FFFFFF` |
| Surface variant | `#2C2C2E` | `#EBEBE8` |
| Hairline | `#38383A` | `#D8D8D4` |
| Text / secondary | `#F2F2F7` / `#AEAEB2` | `#1C1C1E` / `#636366` |
| Accent (sage) | `#B8D4A4` | `#4F7046` |
| Error | `#FF6961` | `#C73A32` |

### 10.3 Type
Apple-scale sizes: 44 (hero figure), 34 (screen title), 17 (row title and body), 15, 13, 11. Letter spacing 0. Money uses tabular numerals. Currency is always formatted by one function, `formatInr`, with Indian digit grouping (₹1,24,860.40), written by hand so it is identical on every device.

### 10.4 Components
`GroupedCard`, `ScreenTitle`, `SectionLabel`, `ListDivider`, `PrimaryButton`, `SecondaryButton`, `AppTextField`, `DetectedDot`, plus `formatInr` and `displayMerchant`. Screens compose these instead of restyling Material widgets.

### 10.5 The signature detail
A small sage dot on every payment the app caught by itself. Manual entries have none, so the mark always means "detected".

### 10.6 The logo
A bold geometric P: a muted sage bowl behind a bright sage stem, with one off-white dot in the bowl's counter (the same dot as above), on graphite. It is a layered vector icon: background, foreground and a monochrome layer for Android 13+ themed icons. The splash shows the same icon as a tile and notifications use a single-colour version. Sources are in `docs/logo/`; the brief and alternative prompts are in `docs/LOGO_PROMPT.md`.

### 10.7 Accessibility and robustness
Layouts are checked at 200% text size (settings values stack under their labels; tab labels stay on one line), contrast values are documented in `Color.kt`, the detected dot has a content description, and the app draws edge to edge on Android 15+.

---

## 11. Architecture

- **One Gradle module (`:app`), one Activity for the app** (`MainActivity`) plus two small popup activities and the system components.
- **Layers:** UI (Compose screens and ViewModels) → `TransactionRepository` and `MerchantMemory` → Room DAOs. Detection channels sit beside the UI and call `UnifiedTransactionDetector`.
- **State:** ViewModels expose `StateFlow` from Room Flows (`stateIn` with a five-second subscription timeout). ViewModels are built with small hand-written factories from the Application's singletons; there is no DI framework.
- **Application object** (`IntentPayApplication`) owns the database, repository, merchant memory, detector and DataStore, seeds the default budget and schedules the reminder.
- **Navigation:** Navigation Compose with five tab routes (summary, analytics, history, insights, settings) plus add payment, QR scanner, pending review, categories and merchant rules; tab changes use short fades.
- **Threading:** Room and parsing run on `Dispatchers.IO`; receivers use `goAsync()`.

### Package map (about 5,000 lines of Kotlin in `app/src/main`)
| Package | What lives there |
|---|---|
| `data/detection` | SMS receiver and parser, notification listener and parser, accessibility service, the unified detector |
| `data/local` | Room entities, DAOs, database and migration, DataStore |
| `data/repository` | `TransactionRepository`, `CategoryRepository`, `MerchantRuleRepository`, Google Sheets service, sync worker |
| `data/rules` | `MerchantRuleLogic` (pure: rule list with names and payment counts, search and filters, which payments to re-file) |
| `categorization` | `MerchantMemory`, `KeywordRules`, merchant-key normaliser |
| `data/alerts` | `BudgetAlerts` (pure policy), `BudgetAlertEngine` (watches data, posts notifications) |
| `data/insights` | `InsightsCalculator` (pure: pace, comparisons, weekday totals, merchants, category changes, habits) |
| `domain/models` | `Category`, `CategoryItem`, `CategoryCatalog`, name rules and colour swatches |
| `workers` | `ReminderWorker` |
| `utils` | `ExportManager`, `PermissionHelper` |
| `ui/...` | splash, onboarding, dashboard, analytics, history, settings, manual payment, QR scanner, pending review, reflection, intercept, theme, components |

---

## 12. Permissions, privacy and security

| Permission or access | Why |
|---|---|
| `RECEIVE_SMS`, `READ_SMS` | Read bank payment SMS (runtime permission, optional) |
| `POST_NOTIFICATIONS` | The daily reminder (Android 13+) |
| `CAMERA` | Scan UPI QR codes (asked when used) |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Google Sheets sync only |
| Notification access (system setting) | Read payment notifications from four UPI apps |
| Accessibility service (system setting) | Catch the payment screen from four UPI apps |
| `WRITE_EXTERNAL_STORAGE` (API 28 and below) | Legacy export |

Telephony and camera are declared optional so the app installs on tablets and Chromebooks.

**Privacy and hardening:** no backend and no third-party analytics; `allowBackup` is off and backup and data-extraction rules exclude the database and settings; cleartext traffic is blocked; the accessibility service and notification listener are limited to four named packages; debug logs that could contain payment text are compiled out of release builds; release builds are minified and resource-shrunk, with keep rules for Room entities, Gson, the Google API client, coroutines and ML Kit's reflection-based setup.

**Sensitivity note:** the accessibility service and SMS permission are powerful and Google Play restricts both; distribution outside sideloading would need a policy review.

---

## 13. Technology and tooling

- **Language and UI:** Kotlin 2.2, Jetpack Compose (BOM 2026.08.00), Material 3, Navigation Compose 2.10.
- **Storage:** Room 2.8 (KSP 2.3.14), DataStore.
- **Background:** WorkManager 2.12, Kotlin coroutines and Flow.
- **Camera and vision:** CameraX 1.7, ML Kit Barcode Scanning 17.3.
- **Google:** Play Services Auth, Google API Client, Sheets v4.
- **Other:** Gson for JSON export.
- **Build:** Android Gradle Plugin 9.5.3, Gradle 9.6.0, JDK 17, `minSdk 26`, `compileSdk 37`, `targetSdk 36`, version 1.0.

---

## 14. Quality: tests, CI, how to run

### 14.1 Tests
- **133 unit tests, none skipped:** SMS parser (amounts, rupee symbol, UPI ref, multi-word merchants, VPA handles, credit senders, HDFC, SBI and ICICI formats, one-time passwords), notification parser (including expanded text), payment-screen success tracking, keyword rules, budget alert policy, category catalog and name rules, export labels, every insight (including month and time-zone edges), merchant key normalisation, merchant memory, merchant rule listing, search and re-filing, duplicate detection, formatting (Indian grouping, merchant display).
- **28 on-device tests:** the payment-detected dialog (display, Save stores the purpose, Later flags for review), the QR-result handling on Add payment, the Settings save (keeps the reminder time and other fields, no lost writes), custom categories against a real database (add, rename, duplicate rejection, delete moves payments back and forgets merchants), the alert state round trip, the Categories screen, the Insights screen against a real database, and merchant rules (re-filing past payments, validation, keeping usage history, forgetting a rule, and the screen's edit, add and forget flows). Run with `./gradlew :app:connectedDebugAndroidTest` on an emulator or phone (these are not run in CI).
- The emulator camera cannot decode a real QR image, and the OS does not allow a test to post a notification as another app, so those two paths are covered through their parsers and result handlers rather than end to end.

### 14.2 CI
GitHub Actions: **Android CI** (assemble debug, unit tests, lint on every pull request and on `main`) and **Security** (dependency review and a dependency report). Actions are pinned to commit hashes. Dependabot opens weekly update pull requests for Gradle and for Actions.

### 14.3 Commands
```
./gradlew assembleDebug            # debug build
./gradlew assembleRelease          # minified release (signs with debug key if no keystore is set)
./gradlew testDebugUnitTest        # unit tests
./gradlew lintDebug                # lint
./gradlew connectedDebugAndroidTest  # on-device tests
```
A release keystore is supplied through the `KEYSTORE_PATH` environment variables described in the README; without it the release build falls back to the debug signature.

---

## 15. How it got here

The first commit was in April 2026 and the repository has since had about fifty commits and thirty-eight pull requests. In outline: an original prototype with a glass-style interface; a hardening phase (permissions flow, manifest fixes, R8 rules, merchant memory fixes, notification and parser fixes, a network-constrained sync worker, clock-time reminders, duplicate-check logic, a JUnit test harness); a full redesign onto the Apple-style system in this document; a toolchain upgrade (AGP 9, Gradle 9.6, `compileSdk` 37, current AndroidX and Compose); a release-build fix for ML Kit; on-device tests; a new logo; and cleanup (large binaries and personal data untracked, history rewritten to remove them, stale branches deleted).

---

## 16. Honest limitations

Fixed since the first version of this document: the accessibility dialog firing on cancelled payments; short keywords matching inside unrelated names; the Settings save resetting the reminder time (and a race between its two writes); no way to change the reminder time; destructive database fallback; Google Sheets failing when the year's tab did not exist, and sync only running after a reflection; SMS formats beyond HDFC; the unused chart dependency; and the status-bar clock on the light-mode reflection sheet.

What remains, in rough order of importance:
1. **Live channels are unproven on a real phone.** Reading a real QR code, and real GPay, PhonePe, Paytm or BHIM notifications and screens, have not been exercised end to end in this project's testing. The accessibility success detection depends on those apps' wording, which can change.
2. **SMS and notification parsing target common English-language Indian bank and UPI formats** (HDFC, SBI, ICICI and similar). Banks that format messages very differently, or non-English messages, will not parse.
3. **Keyword hints are still a heuristic.** They are far stricter now, but an unlisted merchant stays Uncategorized until the person teaches it.
4. **Google Sheets:** the spreadsheet ID is stored in a field still named for Drive folders in the database (the label in the app says Spreadsheet ID), and the Google sign-in flow depends on OAuth configuration that is not verifiable here.
5. **Reminder flags:** the three-day re-prompt and weekly report settings exist in the data but nothing acts on them. **Budget alerts** are local notifications only, fire when the app process runs (it does for any new payment), and use the same month and day boundaries as Summary.
6. **Not in the app yet:** weekly or monthly reports, template-driven export, "snooze" or "not a transaction" actions, a biometric lock, multiple accounts or currencies.
7. **Distribution:** SMS and accessibility permissions are restricted by Google Play, so the realistic route today is sideloading.
8. **Merchant rules:** a rule stores only the normalised key, so a rule added by hand shows a tidied key as its name until a payment from that merchant arrives; two spellings that normalise to the same key are one rule.

---

## 17. What could come next

In rough priority: the three-day re-prompt; creating a category straight from a category picker; a "not a transaction" action; a real-device test pass for the live channels; and a decision on how to distribute the app.

---

## 18. Glossary

- **UPI:** Unified Payments Interface, India's instant payment network.
- **VPA:** virtual payment address, such as `name@bank`.
- **UPI Ref:** the 12-digit transaction reference banks print in SMS.
- **Reflection:** the "what was this for?" prompt on a large payment.
- **Reflection threshold:** the amount above which the prompt appears (default ₹200).
- **Pending review:** payments flagged for a category.
- **Merchant memory:** the learned map from merchant to category.
- **Detected dot:** the sage dot marking a payment the app caught itself.
- **Channel:** one of the ways a payment is detected (SMS, notification, accessibility, manual).

---

## 19. Repository layout

```
Intent_Pay/
  app/                  the Android app (src/main, src/test, src/androidTest)
  docs/                 this document, the logo brief and logo sources (docs/logo/)
  .github/              CI, security workflow, Dependabot
  ARCHITECTURE.md       the original vision document (design section updated; later sections are the early concept)
  PROJECT_STATUS.md     an earlier engineering review (largely superseded)
  OVERNIGHT_REPORT.md   notes from an earlier automated hardening pass
  README.md             short overview and build notes
  analyze.py, read_excel.js   one-off helper scripts from the project's early spreadsheet analysis
  LICENSE               MIT, copyright Justin Varghese
```
