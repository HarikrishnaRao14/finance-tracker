# Arthix roadmap and status

_Last updated: 25 Dec 2026._

## Done
| Version | What |
|---|---|
| 0.1 | Bank SMS tracking (every 3 h + Sync now), categories, smart budget, bills and reminders, cash entries |
| 0.2.x | ICICI/Union/credit card formats, duplicate handling ("Possible duplicate"), accounts and statements, frequent payee suggestions, SMS activity screen, dark themes, the name Arthix, in-app updates, emulator screenshot checks |
| 0.3 (Dec 2026) | **Pay cycle** (salary to salary, chosen in Settings); **real account balances** (from bank SMS balances or a balance you type in, opening balance on salary day → now, card amount owed); **own transfers to your own name** are not spending; **Analysis**: account filter, "Paid from" breakdown, account split per category; cash flow card no longer overlaps big numbers |
| 0.3.24 (25 Dec 2026) | **People** category: UPI/bank payments to a person (name like "Ramesh Kumar", UPI ID like ramesh123@oksbi or a mobile number) are sorted automatically instead of "to review". Shops, companies and payment gateways are kept out. Old "Uncategorised" items are re-sorted once (`Categorizer.VERSION`). |

## Known issues to look at next
1. **"Payment ₹2,653 · ICICI" shows no payee or account.** An SMS format the parser doesn't know yet,
   possibly the ICICI credit card or an autopay. Get the original SMS text (tap the transaction →
   Show original SMS), add it to `SmsParserTest`, fix the parser, bump `SmsParser.VERSION`.
2. **"To review" count** (43 in October): 0.3.24 moves payments to people into **People**. Small shops
   with unknown names still need sorting once (the choice is remembered for that payee). Check the new
   count on the phone; if shops still dominate, add a "Shops" keyword list or a bulk "sort by payee" view.
3. ICICI UPI SMS don't include a balance. The user must type in the ICICI balance once (Home →
   Your money → Set). Union SMS do include it.
4. The credit card's "available limit" in SMS is not used. The card balance shown is the amount owed,
   from a typed-in starting amount.

## Next big feature: household (family) sharing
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
