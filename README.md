# Kharcha

A free, open-source expense tracker for Android, made for India. No ads, no account, no internet access and no limits.

## What it does

- **Expenses and income:** log as many as you like, with categories, a note, who you paid and the date.
- **Categories:** 23 Indian defaults (food, groceries, rent, EMI, mobile recharge and more). Add, rename, recolour or delete your own.
- **Budgets:** a monthly limit for any category, with a bar that shows how much is used and turns red when you go over.
- **Savings goals:** a target, a date and how much to save each month to get there. Add or take out money.
- **Loans and EMIs:** EMI worked out from the amount, rate and months; mark each EMI paid (and log it as an expense if you want); see what is still owed and the total interest. No-cost EMIs work too (0%).
- **Split bills:** split equally or by custom shares, tick people off as they pay you back, and see who owes what.
- **Insights:** spending by category, the last 6 months of spending and income, your top places, and your average spend a day.
- **Other currencies:** enter an amount in USD, AED or any currency; it is saved in rupees at the rate you set.
- **Export and backup:** all entries as a CSV file for Excel or Google Sheets, plus a full backup file you can restore on a new phone.
- Indian number format everywhere (₹12,34,567).

Every limit is off: there is no cap on entries, budgets, goals, loans, splits or categories.

## Privacy

All data is kept in one file in the app's private storage on your phone. The app asks for no permissions at all: no internet, no SMS, no contacts. Android's cloud backup is turned off for the app, so use **More → Back up everything** before you change phones.

## Install

1. Download `kharcha-latest.apk` from the latest build (Actions tab → newest "Build APK" run → `kharcha-apk`), or from Releases.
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
- `core/`: data types, money maths (Indian formatting, EMI, outstanding balance), monthly totals and CSV. Plain Kotlin with unit tests in `app/src/test`.
- `data/`: the JSON file store and backup format.
- `ui/`: the screens (Home, History, Plan, Insights, More) and the add/edit dialogs.

## Licence

MIT. See [LICENSE](LICENSE).
