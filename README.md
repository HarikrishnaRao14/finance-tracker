# Arthix

*Artha* (अर्थ, Sanskrit: wealth, purpose) + tech. A personal Android app that tracks spending from bank SMS. It sorts spends into categories, works out real balances, suggests a budget, reminds you about bills, and helps a family share bills.

**Privacy:** your SMS and money data never leave the phone. The only network use is the update check, which downloads `version.json` and the APK from this repo's releases. Family bills are also stored only on this phone for now.

## What's new in 0.4
- **Sort by payee.** The "To sort" filter in Spends groups items by payee: *"Sodexo Pay · 6 payments · ₹660 · Suggested: Food"*. One tap sorts all of them and remembers the choice for future SMS.
- **Credit card limit.** Type your card's total limit once. The amount you owe is then worked out from the "available limit" in every card SMS (total limit − available), so it corrects itself.
- **Family bills.** Bills → **Family**: create a household (e.g. "Rao Home"), add members, and add shared bills with an equal, fixed, percentage or one-person-pays split. Each month you see every member's share as **Pending / Partial / Paid** and their totals, and you get a reminder before a due date while someone's share is pending. For now this lives on your phone and you mark who paid. Family members joining from their own phones comes later.
- **Calmer look.** Five minimal presets (**Slate**, Sage, Sand, Plum, Mono), each in light and dark, with toned-down colours. Choose **Follow phone**, Light or Dark in Settings → Look.

## All features
- **Bank SMS auto-tracking.** On first launch the app finds the banks that send you SMS, and you choose which ones to track. New SMS are checked every 3 hours, and there's also a "Sync now" button.
- **Skips non-transactions.** OTPs, promos, failed payments, "will be debited" notices and balance alerts are ignored.
- **No double counting.** Duplicate alerts are merged. A late second alert for the same payment is flagged as a **possible duplicate** and isn't counted until you keep it.
- **Own transfers.** Money moved between your own accounts, or sent to your own name, is marked "Own transfer" and isn't counted as spend or income.
- **Categories that learn.** Change a payee's category once and future payments follow. Payments to people go to **People** automatically, and frequent payees get suggestions (e.g. "Paid 9 times at lunch time: set as Food?").
- **Pay cycle.** Home and Analysis follow your salary-to-salary period, with days to salary and a per-day spend guide.
- **Real balances.** Each account's balance comes from bank SMS balances or one you type in. Credit cards show the amount owed.
- **Accounts and statements.** Every bank account and card gets its own statement (money in, money out, last balance or available limit).
- **Analysis.** Where the money went, per category and per account ("Paid from"), plus a **smart budget** from your last 3 months, checked against a 50/30/20 split.
- **Bills.** Reminders before each due date, autopay or manual. A bill is ticked off automatically when a matching debit SMS arrives.
- **Cash entries**, an **SMS activity** screen (what happened to every bank SMS), and a bundled Poppins font.

## Install on your phone
**Direct link (always the newest build):**
https://github.com/HarikrishnaRao14/finance-tracker/releases/latest/download/arthix.apk

1. Open the link on your phone. The APK downloads directly, with no zip and no login.
2. In India, Play Protect blocks SMS-reading apps installed from a browser. Pause it while you install: Play Store > profile > Play Protect > ⚙️ > turn off "Scan apps", install, then turn it back on.
3. After that, **Arthix updates itself.** Each time you open it, it checks this repo's latest release. If there's a new version, an "Update now" banner appears. Tap it, then tap Install.
4. Every build is signed with the same key, so updates keep your data.

**Samsung tip:** go to Settings > Apps > Arthix > Battery and choose **Unrestricted**, and keep the app out of "Sleeping apps". Otherwise the 3-hour check may not run.

## Project layout
```
app/src/main/java/com/harikrishnarao/financetracker/
  domain/   pure logic, no Android: models, SMS matchers, budget, pay cycle, balances,
            payee insights, sort by payee, household splits
  sms/      BankDirectory, SmsParser, Categorizer, SmsReader
  data/     Room database + migrations, DataStore settings, FinanceRepository, HouseholdRepository
  work/     3-hourly SMS sync, daily bill and family reminders, notifications
  update/   in-app updater (latest GitHub release)
  ui/       Compose screens: home, spends, analysis, bills (+ family), settings, onboarding; themes
app/src/test/          JVM tests: parser, domain logic, full SMS pipeline, database migrations
app/src/androidTest/   ScreenshotTest: opens every screen on an emulator with sample data
```

## How builds and releases work
- Every push to `main` or a `feature/...` branch runs `.github/workflows/ci.yml`: unit tests, lint and a debug APK, then an Android 14 emulator opens every screen and uploads screenshots to the `ci-screenshots` pre-release.
- A commit on `main` whose message starts with **`Release: `** publishes `arthix.apk` and `version.json` as the latest GitHub Release, but only if the tests and screen checks pass. The text after `Release: ` is the update note shown in the app.
- Database changes always come with a migration and a test, so updates never wipe data.

## Local build
Requires JDK 17 and the Android SDK (or Android Studio).
```
./gradlew testDebugUnitTest assembleDebug
```

Developer notes: [CLAUDE.md](CLAUDE.md) (project rules), [docs/ROADMAP.md](docs/ROADMAP.md) (status and plans), [docs/TEST_PLAN.md](docs/TEST_PLAN.md).
