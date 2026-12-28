# Kharcha

A free, open-source expense tracker for Android, made for India. No ads, no account, no internet access and no limits.

## What it does

- **Expenses and income:** log as many as you like, with categories, a note, who you paid and the date.
- **Categories:** 23 Indian defaults (food, groceries, rent, EMI, mobile recharge and more). Add, rename, recolour or delete your own.
- **Budgets:** a monthly limit for any category, with a bar that shows how much is used and turns red when you go over.
- **Savings goals:** a target, a date and how much to save each month to get there. Add or take out money.
- **Money you lend (and borrow):** record who you gave money to, their phone number, the amount and currency, the date, a due date or a set of weekly or monthly instalments, and the interest (% a month, % a year, or a flat %). Kharcha works out the interest, the total due and what's left, and marks each loan Active, Overdue or Repaid. Record part or full payments, see the instalment schedule and payment history, view everything per person, search, filter by status, and export loans and payments to CSV.
- **Reminders:** a notification on your phone before and on each due date, and when a loan is overdue (day 1, 3, 7, then weekly). One tap opens WhatsApp or SMS with a polite reminder to the borrower, which you check and send yourself.
- **Bank loans and EMIs:** EMI worked out from the amount, rate and months; mark each EMI paid (and log it as an expense if you want); see what is still owed and the total interest. No-cost EMIs work too (0%).
- **Split bills:** split equally or by custom shares, tick people off as they pay you back, and see who owes what.
- **Insights:** spending by category, the last 6 months of spending and income, your top places, and your average spend a day.
- **Other currencies:** enter an amount in USD, AED or any currency; it is saved in rupees at the rate you set.
- **Export and backup:** all entries as a CSV file for Excel or Google Sheets, plus a full backup file you can restore on a new phone.
- Indian number format everywhere (₹12,34,567).

Every limit is off: there is no cap on entries, loans, budgets, goals, splits or categories.

## Privacy

All data is kept in one file in the app's private storage on your phone. The app has no internet, SMS or contacts permission. It asks only to show notifications (for loan reminders) and to run when the phone restarts (so reminders keep working). It never sends a message for you: the borrower reminder opens WhatsApp or your SMS app with the text filled in, and you press send. Android's cloud backup is turned off for the app, so use **More → Back up everything** before you change phones.

## Install

1. Download the newest `kharcha-v*.apk` from the latest build (Actions tab → newest "Build APK" run → `kharcha-apk`), or from Releases.
2. Open it on your phone. Android asks you to allow installs from this source (your browser or file manager) the first time. Allow it, then tap Install.
3. Play Protect may say it doesn't recognise the app, because it isn't from the Play Store. Choose **Install anyway**.

## Build it yourself

Needs JDK 17 and the Android SDK (Android Studio has both).

```
./gradlew testDebugUnitTest assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Pushing to GitHub builds it automatically with the workflow in `.github/workflows/build.yml`; pushing a tag such as `v1.0.0` attaches the APK to a release.

## Code

- Kotlin and Jetpack Compose (Material 3), min Android 8.0 (API 26), target Android 15 (API 35).
- `core/`: data types, money maths (Indian formatting, EMI, outstanding balance), lending maths (`Lending.kt`: simple interest, instalments, status, reminders), monthly totals and CSV. Plain Kotlin with unit tests in `app/src/test`.
- `data/`: the JSON file store and backup format.
- `ui/`: the screens (Home, Entries, Loans, Plan, Insights, More) and the add/edit dialogs.
- `remind/`: the daily reminder alarm and notifications.

## Licence

MIT. See [LICENSE](LICENSE).
