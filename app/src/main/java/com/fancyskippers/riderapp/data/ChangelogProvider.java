package com.fancyskippers.riderapp.data;

import java.util.ArrayList;
import java.util.List;

/**
 * Stores versioned release notes categorized into Added, Updated, and Removed features.
 */
public final class ChangelogProvider {

    public enum ChangeType {
        ALL("All"),
        ADDED("Added"),
        UPDATED("Updated"),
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
        public final ChangeType type;
        public final String title;
        public final String description;

        public ChangelogEntry(String version, ChangeType type, String title, String description) {
            this.version = version;
            this.type = type;
            this.title = title;
            this.description = description;
        }
    }

    private ChangelogProvider() {
    }

    public static List<ChangelogEntry> getEntries(ChangeType filter) {
        List<ChangelogEntry> all = new ArrayList<>();

        // v1.6.0
        all.add(new ChangelogEntry("v1.6.0", ChangeType.ADDED,
                "Rotatable Heatmap & North Reset",
                "Rotate the heatmap freely using two-finger twist gestures and tap the Compass/North button to snap back to 0°."));
        all.add(new ChangelogEntry("v1.6.0", ChangeType.ADDED,
                "Add Future / Custom Features in Settings & Sidebar",
                "Create custom future features, checklists, or rider shortcuts in Feature Options & Settings and pin them to the sidebar."));
        all.add(new ChangelogEntry("v1.6.0", ChangeType.UPDATED,
                "Sidebar Quick Actions",
                "Added quick + Ride, + Expense, and dynamic Custom Features section directly in the sidebar."));

        // v1.5.0
        all.add(new ChangelogEntry("v1.5.0", ChangeType.ADDED,
                "Sidebar Navigation Drawer",
                "Slide-out sidebar organizing Earnings, Heatmap, History, Bubble, Wallet, Quick Calc, Feature Options, and App Updates."));
        all.add(new ChangelogEntry("v1.5.0", ChangeType.ADDED,
                "Feature Controls & Options Settings",
                "Toggle features on/off and customize low-wallet alert threshold, bubble fuel preset, default bubble fare, and auto-tag GPS."));
        all.add(new ChangelogEntry("v1.5.0", ChangeType.ADDED,
                "What's New Viewer (Added / Updated / Removed)",
                "Filter buttons to inspect Added, Updated, and Removed features across every app release."));
        all.add(new ChangelogEntry("v1.5.0", ChangeType.UPDATED,
                "Top Header & Quick Actions",
                "Added hamburger sidebar button and a quick Updates button for faster one-hand navigation."));

        // v1.4.0
        all.add(new ChangelogEntry("v1.4.0", ChangeType.ADDED,
                "Bubble Undo, Custom Fare Stepper & Pin Spot",
                "Undo last entry, step custom fares (-10/+10/+50), pin GPS spots, and toggle Shift Timer directly in the floating bubble."));
        all.add(new ChangelogEntry("v1.4.0", ChangeType.ADDED,
                "Rider Wallet, Shift Timer & CSV/JSON Backup",
                "Track wallet credit with low-balance alerts, live ₱/hr shift rate, tap-to-edit entries, and CSV/JSON export & restore."));
        all.add(new ChangelogEntry("v1.4.0", ChangeType.ADDED,
                "Heatmap Search Bar & Green/Orange/Red Legend",
                "Search places/cities with Geocoder fallback, preview Morning/Midday/Evening/Night shifts, and see Few (Green), Fair (Orange), Critical (Red), and My Pin (Blue)."));
        all.add(new ChangelogEntry("v1.4.0", ChangeType.UPDATED,
                "Auto-Heatmap & Cash in Pocket",
                "Option to auto-tag GPS pickups when logging rides and separate Cash in Pocket from Cashless earnings."));

        // v1.3.0
        all.add(new ChangelogEntry("v1.3.0", ChangeType.ADDED,
                "Bottom Navigation & Live GPS Blue Dot",
                "Moved to 3-tab bottom bar, added live MyLocationNewOverlay blue dot, and nearest distance-sorted hotspot cards."));
        all.add(new ChangelogEntry("v1.3.0", ChangeType.REMOVED,
                "Top TabLayout Bar",
                "Removed the cramped mid-screen TabLayout in favor of BottomNavigationView and full-height screens."));

        // v1.2.0
        all.add(new ChangelogEntry("v1.2.0", ChangeType.ADDED,
                "Floating Overlay Bubble & Demand Heatmap",
                "Added Riders Helper foreground overlay bubble over Angkas and OpenStreetMap demand heatmap."));
        all.add(new ChangelogEntry("v1.2.0", ChangeType.UPDATED,
                "App Renamed to Riders Helper",
                "Renamed from Angkas Rider Calc to Riders Helper."));

        // v1.1.0 & v1.0.0
        all.add(new ChangelogEntry("v1.1.0", ChangeType.ADDED,
                "Daily Earnings, Expenses & Goal Tracker",
                "Added gross/commission/tips/expense dashboard, daily goal bar, quick calc, and history."));
        all.add(new ChangelogEntry("v1.1.0", ChangeType.REMOVED,
                "Starter Hello-World Placeholder Screen",
                "Replaced the v1.0.0 minimal template screen with the interactive rider dashboard."));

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
