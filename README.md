# Riders Helper

Offline-first Android companion app for motorcycle ride-hailing riders to track daily earnings, run a floating overlay bubble over the Angkas app, and view a demand heatmap of high-booking areas and pinned pickup spots.

## Features

- **Floating Overlay Bubble (`Bubble On`):** Runs as a persistent draggable bubble on top of other apps (such as Angkas) so you can view live Net Take-Home Profit and log `+₱60` / `+₱100` / `+₱150` / `+₱200` rides or `-₱100 Fuel` in one tap without leaving your ride app.
- **Daily Earnings Calculator:** Tracks Gross Fares, editable Platform Commission (`20%` default), Tips/Bonuses, Daily Expenses, Cash vs. Cashless breakdown, and Daily Goal progress (`₱1,500` default).
- **Map & Demand Heatmap (`Heatmap` tab):** Interactive OpenStreetMap view showing time-of-day weighted Metro Manila rush hubs/places alongside your own pinned booker/pickup spots. *(Note: estimated commuter hotspots and user-pinned spots are used because private live Angkas server booking feeds are not publicly accessible.)*
- **History & Share:** Review past daily totals and share formatted daily summaries.

## Build APK Locally

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
