package com.fancyskippers.riderapp.data;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores versioned release notes with dates categorized into Added, Updated, Fixed, and Removed.
 */
public final class ChangelogProvider {

    public enum ChangeType {
        ALL("All"),
        ADDED("Added"),
        UPDATED("Updated"),
        FIXED("Fixed"),
        REMOVED("Removed");

        private final String label;

        ChangeType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    public static class ChangelogEntry {
        public final String version;
        public final String date;
        public final ChangeType type;
        public final String title;
        public final String description;

        public ChangelogEntry(
                String version,
                String date,
                ChangeType type,
                String title,
                String description
        ) {
            this.version = version;
            this.date = date;
            this.type = type;
            this.title = title;
            this.description = description;
        }
    }

    private ChangelogProvider() {
    }

    public static List<ChangelogEntry> getEntries(ChangeType filter) {
        List<ChangelogEntry> all = new ArrayList<>();

        // v1.9.0
        all.add(new ChangelogEntry("v1.9.0", "2026-12-08", ChangeType.ADDED,
                "Ride Screenshot / Receipt Upload (Offline OCR)",
                "Upload Angkas or MC-taxi completed ride screenshots from the Dashboard, Sidebar, Log Ride dialog, or Riders Bot to auto-extract Total Earnings, Total Payment, Payment Method, Booking ID, and pickup/dropoff route into Logged Rides and History."));
        all.add(new ChangelogEntry("v1.9.0", "2026-12-08", ChangeType.ADDED,
                "History Day Breakdown & Attached Receipt Viewer",
                "Tap any date card in History to inspect all rides and expenses for that day and view attached ride screenshots anytime."));

        // v1.8.0
        all.add(new ChangelogEntry("v1.8.0", "2026-12-08", ChangeType.ADDED,
                "Riders Bot (On-Device AI Assistant)",
                "Built-in rider assistant that answers earnings/goal/hotspot questions, logs rides & fuel by text command, and optionally connects to a user Gemini API key."));
        all.add(new ChangelogEntry("v1.8.0", "2026-12-08", ChangeType.ADDED,
                "Night Map Mode, Heading-Up Auto-Rotate & Arrow Icon",
                "Auto/Day/Night dark map filter, directional rider arrow, and Heading-Up auto-rotation while moving."));
        all.add(new ChangelogEntry("v1.8.0", "2026-12-08", ChangeType.ADDED,
                "Road Alerts, Route Preview, City Jump, Offline Cache & Voice Alerts",
                "Report Traffic/Flood/Gas/Shade alerts, preview OSRM road route lines, jump to Metro Manila/Cavite/Cebu/Davao, cache map offline, cluster markers, and hear Red-zone TTS alerts."));

        // v1.7.0
        all.add(new ChangelogEntry("v1.7.0", "2026-12-08", ChangeType.ADDED,
                "Waze-Style Heatmap HUD & Speedometer",
                "Added live GPS speed (km/h), auto-follow re-center mode, 1-tap rider report tags (High Bookings, Mall Queue, Office Rush, Slow), and slide-up destination Go card."));
        all.add(new ChangelogEntry("v1.7.0", "2026-12-08", ChangeType.ADDED,
                "Fixed Features Filter, Release Dates & APK Version Card",
                "Changelog now shows the installed APK version, release dates on every item, and dedicated Added, Updated, Fixed, and Removed filter buttons in both dialog and sidebar."));
        all.add(new ChangelogEntry("v1.7.0", "2026-12-08", ChangeType.UPDATED,
                "Waze-Style Destination Preview",
                "Tapping any map pin or hotspot card opens a rider-friendly Go card with distance, estimated ride time, and 1-tap Navigate."));

        // v1.6.0
        all.add(new ChangelogEntry("v1.6.0", "2026-12-08", ChangeType.ADDED,
                "Rotatable Heatmap & North 0° Reset",
                "Rotate the heatmap freely with two-finger twist gestures and tap N 0° to snap back north."));
        all.add(new ChangelogEntry("v1.6.0", "2026-12-08", ChangeType.ADDED,
                "Custom Future Features in Settings & Sidebar",
                "Create custom future features/checklists inside Feature Options & Settings and pin them to the sidebar."));

        // v1.5.0
        all.add(new ChangelogEntry("v1.5.0", "2026-12-08", ChangeType.ADDED,
                "Sidebar Navigation Drawer & Feature Controls",
                "Added slide-out sidebar organizing all features, feature toggles, and changelog viewer."));
        all.add(new ChangelogEntry("v1.5.0", "2026-12-08", ChangeType.FIXED,
                "Android 7 (API 24–25) Date Formatter Crash",
                "Replaced API 26-only ThreadLocal.withInitial calls in CurrencyFormatter with API 24-compatible ThreadLocal initialization."));
        all.add(new ChangelogEntry("v1.5.0", "2026-12-08", ChangeType.FIXED,
                "Android 13+ Geocoder, Back Navigation & App Icon",
                "Added API 33 GeocodeListener support, synced sidebar selection with Back button navigation, and added the launcher icon."));

        // v1.4.0
        all.add(new ChangelogEntry("v1.4.0", "2026-12-08", ChangeType.ADDED,
                "Bubble Undo, Custom Fare Stepper & Shift Timer",
                "Added Undo, -10/+10/+50 custom fare stepper, + Pin Spot in bubble, Rider Wallet tracking, CSV/JSON backup, and edit dialogs."));
        all.add(new ChangelogEntry("v1.4.0", "2026-12-08", ChangeType.ADDED,
                "Heatmap Search Bar & Green / Orange / Red Legend",
                "Added place/city search and Few (Green), Fair (Orange), Critical (Red), and My Pin (Blue) demand legend."));

        // v1.3.0
        all.add(new ChangelogEntry("v1.3.0", "2026-12-08", ChangeType.ADDED,
                "Bottom Navigation & Live GPS Blue Dot",
                "Added 3-tab BottomNavigationView, live blue GPS dot, and nearest distance-sorted hotspot cards."));
        all.add(new ChangelogEntry("v1.3.0", "2026-12-08", ChangeType.REMOVED,
                "Mid-Screen TabLayout Bar",
                "Removed the old top TabLayout bar in favor of bottom navigation and full-height screens."));

        // v1.2.0 & v1.1.0
        all.add(new ChangelogEntry("v1.2.0", "2026-12-08", ChangeType.ADDED,
                "Floating Overlay Bubble & OpenStreetMap Heatmap",
                "Added foreground floating bubble over Angkas and interactive OpenStreetMap demand heatmap."));
        all.add(new ChangelogEntry("v1.2.0", "2026-12-08", ChangeType.UPDATED,
                "App Renamed to Riders Helper",
                "Renamed app from Angkas Rider Calc to Riders Helper."));
        all.add(new ChangelogEntry("v1.1.0", "2026-12-08", ChangeType.ADDED,
                "Daily Earnings, Expenses & Goal Tracker",
                "Added gross, commission, tips, expenses, daily goal progress, quick calc, and history."));
        all.add(new ChangelogEntry("v1.1.0", "2026-12-08", ChangeType.REMOVED,
                "Starter Hello-World Template Screen",
                "Removed the v1.0.0 placeholder screen and replaced it with the full rider tracker."));

        if (filter == null || filter == ChangeType.ALL) {
            return all;
        }
        List<ChangelogEntry> filtered = new ArrayList<>();
        for (ChangelogEntry entry : all) {
            if (entry.type == filter) {
                filtered.add(entry);
            }
        }
        return filtered;
    }
}
