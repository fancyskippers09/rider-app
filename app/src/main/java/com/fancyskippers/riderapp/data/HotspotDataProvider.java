package com.fancyskippers.riderapp.data;

import com.fancyskippers.riderapp.model.HotspotZone;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Provides estimated Metro Manila commuter demand zones weighted by time of day.
 */
public final class HotspotDataProvider {

    private HotspotDataProvider() {
    }

    public static List<HotspotZone> getEstimatedHotspots() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        boolean morningRush = hour >= 6 && hour < 10;
        boolean eveningRush = hour >= 16 && hour < 21;
        boolean lateNight = hour >= 21 || hour < 6;

        List<HotspotZone> zones = new ArrayList<>();
        zones.add(new HotspotZone(
                "bgc_high_street",
                "BGC High Street / Uptown",
                "Taguig • Business & Dining",
                14.5508, 121.0503,
                eveningRush ? 0.96 : (lateNight ? 0.78 : 0.82),
                "Peak: 5 PM – 10 PM (office & nightlife pickups)",
                false
        ));
        zones.add(new HotspotZone(
                "ayala_cbd",
                "Ayala Ave / One Ayala MRT",
                "Makati CBD • Transit Hub",
                14.5494, 121.0281,
                (morningRush || eveningRush) ? 0.95 : 0.75,
                "Peak: 7–10 AM & 5–8 PM (CBD commuters)",
                false
        ));
        zones.add(new HotspotZone(
                "ortigas_center",
                "Ortigas Center / Megamall",
                "Mandaluyong / Pasig • Mall & BPO",
                14.5847, 121.0567,
                eveningRush ? 0.92 : (morningRush ? 0.84 : 0.74),
                "Peak: 8–10 AM & 5–9 PM (BPO & mall pickups)",
                false
        ));
        zones.add(new HotspotZone(
                "cubao_gateway",
                "Araneta City / Cubao MRT-LRT",
                "Quezon City • Major Terminal",
                14.6208, 121.0531,
                (morningRush || eveningRush) ? 0.90 : 0.72,
                "Peak: All-day bus/train transfer demand",
                false
        ));
        zones.add(new HotspotZone(
                "trinoma_north",
                "TriNoma / SM North EDSA",
                "Quezon City • North Transit Hub",
                14.6531, 121.0329,
                eveningRush ? 0.88 : (morningRush ? 0.85 : 0.68),
                "Peak: 7–9 AM & 5–9 PM (North Ave terminal)",
                false
        ));
        zones.add(new HotspotZone(
                "taft_buendia",
                "Taft Ave / Gil Puyat LRT",
                "Pasay / Manila • Bus & Rail Hub",
                14.5542, 120.9970,
                morningRush ? 0.89 : 0.76,
                "Peak: 6–10 AM & 4–8 PM (commuter interchange)",
                false
        ));
        zones.add(new HotspotZone(
                "moa_bay",
                "SM Mall of Asia / Bay Area",
                "Pasay • Mall & Entertainment",
                14.5351, 120.9822,
                eveningRush ? 0.90 : (lateNight ? 0.76 : 0.70),
                "Peak: 4 PM – 11 PM (mall & EDSA Carousel)",
                false
        ));
        zones.add(new HotspotZone(
                "shaw_greenfield",
                "Shaw Blvd / Greenfield District",
                "Mandaluyong • BPO & MRT",
                14.5802, 121.0535,
                (eveningRush || lateNight) ? 0.86 : 0.72,
                "Peak: Shift changes 6–9 PM & BPO night shifts",
                false
        ));
        zones.add(new HotspotZone(
                "eastwood",
                "Eastwood City",
                "Quezon City • 24/7 BPO Hub",
                14.6091, 121.0793,
                lateNight ? 0.84 : (eveningRush ? 0.82 : 0.66),
                "Peak: BPO shift waves & late-night pickups",
                false
        ));
        zones.add(new HotspotZone(
                "espana_ust",
                "España Blvd / Morayta",
                "Manila • University Belt",
                14.6096, 120.9895,
                (morningRush || eveningRush) ? 0.84 : 0.64,
                "Peak: 7–9 AM & 4–7 PM (school & commuters)",
                false
        ));
        zones.add(new HotspotZone(
                "alabang_atc",
                "Alabang Town Center / Starmall",
                "Muntinlupa • South Hub",
                14.4235, 121.0315,
                eveningRush ? 0.80 : 0.62,
                "Peak: 5–8 PM (south commuter hub)",
                false
        ));
        zones.add(new HotspotZone(
                "timog_morato",
                "Timog / Tomas Morato",
                "Quezon City • Dining & Nightlife",
                14.6335, 121.0352,
                lateNight ? 0.83 : (eveningRush ? 0.78 : 0.55),
                "Peak: 7 PM – 1 AM (restaurants & bars)",
                false
        ));
        return zones;
    }

    public static String getCurrentWindowLabel() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour >= 6 && hour < 10) {
            return "Morning Rush";
        } else if (hour >= 10 && hour < 16) {
            return "Midday Window";
        } else if (hour >= 16 && hour < 21) {
            return "Evening Rush";
        }
        return "Night / BPO Shift";
    }
}
