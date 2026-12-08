package com.fancyskippers.riderapp.data;

import com.fancyskippers.riderapp.model.HotspotZone;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Provides time-of-day weighted demand hubs across Metro Manila and major PH rider cities.
 */
public final class HotspotDataProvider {

    public enum TimeWindow {
        NOW("Now"),
        MORNING("Morning"),
        MIDDAY("Midday"),
        EVENING("Evening"),
        NIGHT("Night");

        private final String label;

        TimeWindow(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    private HotspotDataProvider() {
    }

    public static TimeWindow resolveEffectiveWindow(TimeWindow selected) {
        if (selected != null && selected != TimeWindow.NOW) {
            return selected;
        }
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 6 && hour < 10) {
            return TimeWindow.MORNING;
        } else if (hour >= 10 && hour < 16) {
            return TimeWindow.MIDDAY;
        } else if (hour >= 16 && hour < 21) {
            return TimeWindow.EVENING;
        }
        return TimeWindow.NIGHT;
    }

    public static String getWindowDisplayName(TimeWindow selected) {
        TimeWindow w = resolveEffectiveWindow(selected);
        switch (w) {
            case MORNING:
                return "Morning Rush (6–10 AM)";
            case MIDDAY:
                return "Midday (10 AM–4 PM)";
            case EVENING:
                return "Evening Rush (4–9 PM)";
            case NIGHT:
            default:
                return "Night / BPO Shift (9 PM–6 AM)";
        }
    }

    public static List<HotspotZone> getEstimatedHotspots(TimeWindow selectedWindow) {
        TimeWindow w = resolveEffectiveWindow(selectedWindow);
        boolean morning = w == TimeWindow.MORNING;
        boolean midday = w == TimeWindow.MIDDAY;
        boolean evening = w == TimeWindow.EVENING;
        boolean night = w == TimeWindow.NIGHT;

        List<HotspotZone> zones = new ArrayList<>();

        // Metro Manila Hubs
        zones.add(new HotspotZone(
                "bgc_high_street",
                "BGC High Street / Uptown",
                "Taguig • Business & Dining",
                14.5508, 121.0503,
                evening ? 0.95 : (night ? 0.78 : (midday ? 0.72 : 0.62)),
                "Peak: 5–10 PM (office & nightlife pickups)",
                false
        ));
        zones.add(new HotspotZone(
                "ayala_cbd",
                "Ayala Ave / One Ayala MRT",
                "Makati CBD • Transit Hub",
                14.5494, 121.0281,
                (morning || evening) ? 0.94 : (midday ? 0.70 : 0.52),
                "Peak: 7–10 AM & 5–8 PM (CBD commuters)",
                false
        ));
        zones.add(new HotspotZone(
                "ortigas_center",
                "Ortigas Center / Megamall",
                "Mandaluyong / Pasig • Mall & BPO",
                14.5847, 121.0567,
                evening ? 0.91 : (morning ? 0.80 : (midday ? 0.68 : 0.58)),
                "Peak: 8–10 AM & 5–9 PM (BPO & mall pickups)",
                false
        ));
        zones.add(new HotspotZone(
                "cubao_gateway",
                "Araneta City / Cubao MRT-LRT",
                "Quezon City • Major Terminal",
                14.6208, 121.0531,
                (morning || evening) ? 0.89 : (midday ? 0.71 : 0.55),
                "Peak: Commuter rail & provincial bus transfer",
                false
        ));
        zones.add(new HotspotZone(
                "trinoma_north",
                "TriNoma / SM North EDSA",
                "Quezon City • North Hub",
                14.6531, 121.0329,
                evening ? 0.88 : (morning ? 0.85 : (midday ? 0.65 : 0.48)),
                "Peak: 7–9 AM & 5–9 PM (North Ave terminal)",
                false
        ));
        zones.add(new HotspotZone(
                "taft_buendia",
                "Taft Ave / Gil Puyat LRT",
                "Pasay / Manila • Rail & Bus Hub",
                14.5542, 120.9970,
                morning ? 0.89 : (evening ? 0.82 : 0.59),
                "Peak: 6–10 AM & 4–8 PM (commuter interchange)",
                false
        ));
        zones.add(new HotspotZone(
                "moa_bay",
                "SM Mall of Asia / Bay Area",
                "Pasay • Mall & Entertainment",
                14.5351, 120.9822,
                evening ? 0.90 : (night ? 0.76 : (midday ? 0.68 : 0.46)),
                "Peak: 4–11 PM (mall & EDSA Carousel)",
                false
        ));
        zones.add(new HotspotZone(
                "shaw_greenfield",
                "Shaw Blvd / Greenfield District",
                "Mandaluyong • BPO & MRT",
                14.5802, 121.0535,
                (evening || night) ? 0.86 : 0.66,
                "Peak: 6–9 PM & BPO night shift waves",
                false
        ));
        zones.add(new HotspotZone(
                "eastwood",
                "Eastwood City",
                "Quezon City • 24/7 BPO Hub",
                14.6091, 121.0793,
                night ? 0.88 : (evening ? 0.79 : 0.56),
                "Peak: BPO shift changes & late-night rides",
                false
        ));
        zones.add(new HotspotZone(
                "espana_ust",
                "España Blvd / Morayta",
                "Manila • University Belt",
                14.6096, 120.9895,
                (morning || evening) ? 0.81 : (midday ? 0.66 : 0.42),
                "Peak: 7–9 AM & 4–7 PM (students & commuters)",
                false
        ));
        zones.add(new HotspotZone(
                "timog_morato",
                "Timog / Tomas Morato",
                "Quezon City • Dining & Nightlife",
                14.6335, 121.0352,
                night ? 0.85 : (evening ? 0.74 : 0.45),
                "Peak: 7 PM – 1 AM (restaurants & bars)",
                false
        ));
        zones.add(new HotspotZone(
                "intramuros_lawton",
                "Lawton / Manila City Hall",
                "Manila • Quiet Off-Peak",
                14.5914, 120.9806,
                morning ? 0.74 : (evening ? 0.68 : 0.44),
                "Peak: Morning & afternoon office hours",
                false
        ));

        // South Metro / Cavite / Laguna
        zones.add(new HotspotZone(
                "alabang_atc",
                "Alabang Town Center / Starmall",
                "Muntinlupa • South Hub",
                14.4235, 121.0315,
                evening ? 0.80 : (morning ? 0.72 : 0.52),
                "Peak: 5–8 PM (south commuter hub)",
                false
        ));
        zones.add(new HotspotZone(
                "bacoor_st_dominic",
                "Bacoor / SM Bacoor",
                "Cavite • South Commuter",
                14.4455, 120.9553,
                morning ? 0.78 : (evening ? 0.75 : 0.48),
                "Peak: Morning Manila-bound & evening return",
                false
        ));
        zones.add(new HotspotZone(
                "binan_nuvali",
                "Santa Rosa / Nuvali",
                "Laguna • Commercial Hub",
                14.2471, 121.0574,
                (evening || midday) ? 0.66 : 0.44,
                "Peak: Afternoon & weekend mall traffic",
                false
        ));

        // Cebu & Davao Rider Hubs
        zones.add(new HotspotZone(
                "cebu_it_park",
                "Cebu IT Park / Ayala Center",
                "Cebu City • BPO & Business",
                10.3292, 123.9056,
                (evening || night) ? 0.90 : 0.74,
                "Peak: BPO shifts & evening commuters",
                false
        ));
        zones.add(new HotspotZone(
                "cebu_sm_city",
                "SM City Cebu / Mabolo",
                "Cebu City • Port & Mall",
                10.3118, 123.9182,
                (morning || evening) ? 0.80 : 0.62,
                "Peak: All-day mall & port transfers",
                false
        ));
        zones.add(new HotspotZone(
                "davao_abreeza",
                "Abreeza / Bajada",
                "Davao City • Central Business",
                7.0913, 125.6114,
                evening ? 0.82 : (morning ? 0.72 : 0.54),
                "Peak: 7–9 AM & 5–8 PM",
                false
        ));
        zones.add(new HotspotZone(
                "davao_sm_ecolands",
                "SM City Davao / Ecoland",
                "Davao City • South Terminal",
                7.0493, 125.5887,
                (morning || evening) ? 0.76 : 0.56,
                "Peak: Terminal & mall rush hours",
                false
        ));

        return zones;
    }
}
