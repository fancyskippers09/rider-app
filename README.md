# Angkas Rider Calc (Rider App)

Offline-first Android companion app to help Angkas riders calculate and track their daily earnings, commission deductions, tips, and expenses.

## Features

- **Net Take-Home Profit Dashboard:** Automatically calculates Gross Fares, Platform Commission (editable, default `20%`), Tips/Bonuses, Expenses, and final Net Take-Home Profit (`₱`).
- **Daily Goal Progress:** Set your daily target earnings (default `₱1,500`) and track progress live.
- **Quick Ride Logger:** Log rides in seconds using quick fare chips (`₱60`–`₱300`), tips, Cash vs. Cashless/Wallet payment tracking, and optional route notes.
- **Expense Tracker:** Log Fuel, Food, Load/Data, Maintenance, or Other daily costs.
- **Quick Calculator:** Instant earnings estimator to test gross fares, commission %, tips, and fuel expenses without saving an entry.
- **History & Share:** Review past daily totals and share a formatted daily earnings summary.

## Build APK Locally

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
