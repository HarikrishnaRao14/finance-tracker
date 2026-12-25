# Arthix roadmap and status

_Last updated: 25 Dec 2026._

## Done
| Version | What |
|---|---|
| 0.1 | Bank SMS tracking (every 3 h + Sync now), categories, smart budget, bills and reminders, cash entries |
| 0.2.x | ICICI/Union/credit card formats, duplicate handling ("Possible duplicate"), accounts and statements, frequent payee suggestions, SMS activity screen, dark themes, the name Arthix, in-app updates, emulator screenshot checks |
| 0.3 (Dec 2026) | **Pay cycle** (salary to salary, chosen in Settings); **real account balances** (from bank SMS balances or a balance you type in, opening balance on salary day → now, card amount owed); **own transfers to your own name** are not spending; **Analysis**: account filter, "Paid from" breakdown, account split per category; cash flow card no longer overlaps big numbers |
| 0.4 (planned release 31 Dec 2026, branch `feature/dec31-update`) | **Sort by payee** ("To sort" grouped by payee, one tap per payee, remembered); **credit card limit** (owed = total limit − "Avl Limit" from card SMS, `SmsParser.VERSION` 4, DB v4); **family bills on this phone** (household, members, shared bills with equal/fixed/percent/one-pays splits, Pending/Partial/Paid per member per month, reminders, DB v5); **calm themes** (Slate/Sage/Sand/Plum/Mono, light + dark, follow phone). Owner starts manual testing 1 Jan 2027. |
| 0.3.24 (25 Dec 2026) | **People** category: UPI/bank payments to a person (name like "Ramesh Kumar", UPI ID like ramesh123@oksbi or a mobile number) are sorted automatically instead of "to review". Shops, companies and payment gateways are kept out. Old "Uncategorised" items are re-sorted once (`Categorizer.VERSION`). |

## Known issues to look at next
1. **"Payment ₹2,653 · ICICI" shows no payee or account.** An SMS format the parser doesn't know yet,
   possibly the ICICI credit card or an autopay. Get the original SMS text (tap the transaction →
   Show original SMS), add it to `SmsParserTest`, fix the parser, bump `SmsParser.VERSION`.
2. **"To review" count** (43 in October): 0.3.24 moves payments to people into **People**, and 0.4 adds
   the sort-by-payee view. Check the count on the phone; if unknown shops still dominate, add a "Shops"
   keyword list.
3. ICICI UPI SMS don't include a balance. The user must type in the ICICI balance once (Home →
   Your money → Set). Union SMS do include it.
4. Credit card owed needs the card's total limit typed in once (done in 0.4). Check on the phone that
   ICICI card SMS really carry "Avl Limit"; if the wording differs, add the real SMS to `SmsParserTest`.

## Performance (after the 0.4 release)
From a code check on 25 Dec 2026, most useful first: load only the period on screen (Home and Analysis
load all history), don't load `rawText` in list queries, remember the last update check (once a day),
"battery not low" on background jobs, an index on bankName + accountLast4, then react to incoming SMS
and ship a shrunk release build (same key and package name, or updates stop installing).

## Household (family) sharing
**Status:** phase 1 (on this phone only) is built in 0.4: `domain/Household.kt`, `data/HouseholdData.kt`,
`data/HouseholdRepository.kt`, `ui/bills/FamilyScreen.kt`, family reminders in `work/Workers.kt`.
The admin marks payments for everyone. **Phase 2 (January):** Firebase sync so members see it on their own
phones: the owner creates a Firebase project and adds `google-services.json`, then Google sign-in,
invite code, "I paid" from a member's phone, and SMS matching of family UPI credits.

Agreed design, from the first planning chat:

- **Split the data.** Personal data (SMS, personal budget) stays only on the phone. Household data
  (shared bills, subscriptions, contributions) is synced through the cloud so every member sees it live.
- **Tech:** Firebase Auth (Google sign-in) + Cloud Firestore (works offline, free tier is enough for
  a family). This adds a Firebase project and `google-services.json`; the household part needs internet.
- **Household setup:** the owner creates a household (e.g. "Rao Home") and gets an invite code; family
  members install Arthix, sign in with Google and join with the code. Roles: admin (adds bills, changes
  splits, confirms payments) and member. The admin can also mark payments for members who don't use apps.
- **Shared bills:** amount, due date and split rule (equal, fixed amounts, percentages, one person
  pays all). Example: streaming ₹649 ÷ 4 = ₹162 each.
- **Monthly status:** on the 1st (or each pay cycle) every member gets a row per bill: Pending,
  Partial or Paid. A member taps "I paid", and the admin confirms.
- **Member's screen:** "My share this month ₹X · Paid ₹Y · Pending ₹Z", their bills with status.
- **Reminders:** a notification a few days before a due date, only to members whose share is still
  pending, plus a short summary on the 1st. Reminders are scheduled on each phone (no paid server).
- **Smart link with SMS (owner's phone):** a UPI credit from a family member that matches their share
  suggests marking it paid.
- Suggested order: data model + Firestore rules → household create/join → shared bills and shares →
  member screen → reminders → SMS matching. Add tests for split maths and status rules first.

## Ideas for later
- Export a month to Excel/PDF; app lock with fingerprint; backup and restore file.
