# Arthix: notes for Claude Code

Arthix is a personal Android finance tracker built for Harikrishna Rao (GitHub: HarikrishnaRao14).
It reads bank SMS, works out spending, income, balances and budgets, and keeps everything on the phone.
Start every session by reading `docs/ROADMAP.md` (what's done, what's next) and `git log --oneline -15`.

## How to work with the owner
- He works in SAP SD testing and is not an Android developer. Use **simple, casual English**.
- **Say what you are about to do, step by step, before doing it**, and report results briefly.
- He tests on a **Samsung Galaxy A33, Android 16**, in India. Banks: **Union Bank** (savings), **ICICI** (salary
  account ··719) and an **ICICI credit card**. His salary arrives on the **last working day** of the month.
- He installs updates through the app's own **"Update now" banner**. Releases reach his phone directly, so
  **never publish a release without the full check** (below).
- For family/household work: everyone in the family uses Android.

## Tech stack
Kotlin, Jetpack Compose (Material 3), Room (SQLite), DataStore, WorkManager. No DI framework: `AppContainer`
in `FinanceApp.kt` builds everything. Min SDK 26, target 35, JDK 17.

## Project map
```
app/src/main/java/com/harikrishnarao/financetracker/
  domain/      Pure Kotlin logic, fully unit tested, no Android imports
    Models.kt        Category, TxnType, ParsedSms (money is ALWAYS Long paise)
    Matchers.kt      Deduper (duplicate SMS), TransferMatcher (own transfers), BillMatcher
    BudgetEngine.kt  Smart budget from 3 months of history, 50/30/20, pace
    PayeeInsights.kt Frequent payees + suggested category (e.g. canteen at lunch = Food)
    People.kt        PersonName: does a payee look like a person (-> People category)?
    PayCycle.kt      Salary-to-salary periods (last/first working day, fixed date, early/late salary)
    Balances.kt      Running account balances (SMS balance or typed-in anchor) + OwnName matcher
  sms/         BankDirectory (DLT sender codes), SmsParser (VERSION!), Categorizer, SmsReader
  data/        Room database (Database.kt, migrations), SettingsStore (DataStore), FinanceRepository
  work/        3-hourly SMS sync worker, daily bill reminders, notifications
  update/      In-app updater (reads the latest GitHub release's version.json, installs the APK)
  ui/          Compose screens: home, spends, analysis, bills, settings (+ SMS activity), onboarding
    ViewModels.kt    All view models; Display.kt (spend/income maths for screens); Components.kt
app/src/test/          JVM tests: parser, domain logic, full SMS pipeline, DB migrations (Robolectric)
app/src/androidTest/   ScreenshotTest: opens every screen on an emulator with sample data
.github/workflows/ci.yml   build -> ui-screens (emulator) -> release
```

## Rules that keep the app correct
1. **Money is `Long` paise.** Never use Float/Double for amounts. Show big headline numbers with
   `Format.rupees()` (whole rupees) and lists with `Format.money()`.
2. **Every SMS bug becomes a test first.** Add the real SMS (account numbers masked, e.g. XX719) to
   `SmsParserTest` or `SmsPipelineTest`, see it fail, then fix.
3. **Changing parsing rules? Bump `SmsParser.VERSION`.** The app then rebuilds SMS transactions once
   on the phone (manual entries, payee names and category rules are kept).
   Changing only the automatic categories (`Categorizer`, `PersonName`)? Bump `Categorizer.VERSION`
   instead: it re-sorts only "Uncategorised" items once and deletes nothing.
4. **Changing the database? Bump the Room version, add a `MIGRATION_x_y`, and extend `MigrationTest`.**
   Never use destructive migration: it would wipe his data.
5. Possible duplicates (`possibleDuplicate = true`) never count in totals; `Category.TRANSFER` is neither
   spending nor income. Use `spendByCategory()` / `incomeOf()` in `ui/Display.kt` for all totals.
6. Privacy: SMS and money data never leave the phone. The only network use is the update check.
7. Keep the debug signing key (`app/debug.keystore`). If it changes, updates stop installing over
   the old app and he would lose data.

## Build, test, release
- Local (needs Android Studio or JDK 17 + Android SDK): `./gradlew testDebugUnitTest assembleDebug`
- Every push to `main` runs CI on GitHub: unit tests + lint + APK, then the **ui-screens** job boots an
  Android 14 emulator and runs `ScreenshotTest`. Screenshots are uploaded to the `ci-screenshots`
  pre-release on GitHub. **Look at them before releasing** (`gh release download ci-screenshots`).
- **To release:** make a commit on `main` whose message **starts with `Release: `** (e.g.
  `Release: Pay cycle and balances`). The release job runs only if build and ui-screens both pass. It
  publishes `arthix.apk` + `version.json` as the latest GitHub Release; the phone app offers it as an update.
  The text after `Release: ` becomes the update note he sees, so write it in plain English.
- Direct download link (always the newest release):
  https://github.com/HarikrishnaRao14/finance-tracker/releases/latest/download/arthix.apk
- India: Play Protect blocks SMS-reading apps installed from a browser. He pauses Play Protect to install.
