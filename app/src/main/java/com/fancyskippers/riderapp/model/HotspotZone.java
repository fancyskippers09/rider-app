package com.fancyskippers.riderapp.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Represents a booking demand hotspot, user pickup pin, or Waze-style rider road alert.
 */
public class HotspotZone {
    public static final String TYPE_DEMAND = "DEMAND";
    public static final String TYPE_TRAFFIC = "TRAFFIC";
    public static final String TYPE_FLOOD = "FLOOD";
    public static final String TYPE_GAS = "GAS";
    public static final String TYPE_SHADE = "SHADE";

    private static final long FOURTEEN_DAYS_MS = 14L * 24L * 60L * 60L * 1000L;

    private final String id;
    private final String name;
    private final String areaTag;
    private final double latitude;
    private final double longitude;
    private final double intensity;
    private final String peakInfo;
    private final boolean userLogged;
    private final int bookingCount;
    private final double totalFareLogged;
    private final String alertType;
    private final long updatedAtMs;
    private final long expiresAtMs;

    public HotspotZone(
            String id,
            String name,
            String areaTag,
            double latitude,
            double longitude,
            double intensity,
            String peakInfo,
            boolean userLogged
    ) {
        this(id, name, areaTag, latitude, longitude, intensity, peakInfo, userLogged,
                1, 0.0, TYPE_DEMAND, System.currentTimeMillis(), 0L);
    }

    public HotspotZone(
            String id,
            String name,
            String areaTag,
            double latitude,
            double longitude,
            double intensity,
            String peakInfo,
            boolean userLogged,
            int bookingCount,
            double totalFareLogged
    ) {
        this(id, name, areaTag, latitude, longitude, intensity, peakInfo, userLogged,
                bookingCount, totalFareLogged, TYPE_DEMAND, System.currentTimeMillis(), 0L);
    }

    public HotspotZone(
            String id,
            String name,
            String areaTag,
            double latitude,
            double longitude,
            double intensity,
            String peakInfo,
            boolean userLogged,
            int bookingCount,
            double totalFareLogged,
            String alertType,
            long updatedAtMs,
            long expiresAtMs
    ) {
        this.id = id;
        this.name = name;
        this.areaTag = areaTag;
        this.latitude = latitude;
        this.longitude = longitude;
        this.intensity = Math.max(0.1, Math.min(1.0, intensity));
        this.peakInfo = peakInfo == null ? "" : peakInfo;
        this.userLogged = userLogged;
        this.bookingCount = Math.max(1, bookingCount);
        this.totalFareLogged = Math.max(0.0, totalFareLogged);
        this.alertType = (alertType == null || alertType.isEmpty()) ? TYPE_DEMAND : alertType;
        this.updatedAtMs = updatedAtMs > 0L ? updatedAtMs : System.currentTimeMillis();
        this.expiresAtMs = Math.max(0L, expiresAtMs);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getAreaTag() {
        return areaTag;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public double getIntensity() {
        return intensity;
    }

    /** Applies gentle recency decay to personal pins older than 14 days. */
    public double getEffectiveIntensity() {
        if (!userLogged || !TYPE_DEMAND.equals(alertType)) {
            return intensity;
        }
        long ageMs = Math.max(0L, System.currentTimeMillis() - updatedAtMs);
        if (ageMs <= FOURTEEN_DAYS_MS) {
            return intensity;
        }
        return Math.max(0.35, intensity * 0.80);
    }

    public String getPeakInfo() {
        return peakInfo;
    }

    public boolean isUserLogged() {
        return userLogged;
    }

    public int getBookingCount() {
        return bookingCount;
    }

    public double getTotalFareLogged() {
        return totalFareLogged;
    }

    public String getAlertType() {
        return alertType;
    }

    public long getUpdatedAtMs() {
        return updatedAtMs;
    }

    public long getExpiresAtMs() {
        return expiresAtMs;
    }

    public boolean isExpired() {
        return expiresAtMs > 0L && System.currentTimeMillis() > expiresAtMs;
    }

    public boolean isRoadAlert() {
        return !TYPE_DEMAND.equals(alertType);
    }

    public double getAverageFare() {
        return bookingCount > 0 ? totalFareLogged / bookingCount : 0.0;
    }

    /** Returns alert name or CRITICAL / FAIR / FEW tier label. */
    public String getDemandTierLabel() {
        if (TYPE_TRAFFIC.equals(alertType)) {
            return "TRAFFIC";
        }
        if (TYPE_FLOOD.equals(alertType)) {
            return "FLOOD";
        }
        if (TYPE_GAS.equals(alertType)) {
            return "GAS";
        }
        if (TYPE_SHADE.equals(alertType)) {
            return "SHADE";
        }
        double eff = getEffectiveIntensity();
        if (eff >= 0.85) {
            return "CRITICAL";
        }
        if (eff >= 0.65) {
            return "FAIR";
        }
        return "FEW";
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("name", name);
        obj.put("areaTag", areaTag);
        obj.put("latitude", latitude);
        obj.put("longitude", longitude);
        obj.put("intensity", intensity);
        obj.put("peakInfo", peakInfo);
        obj.put("userLogged", userLogged);
        obj.put("bookingCount", bookingCount);
        obj.put("totalFareLogged", totalFareLogged);
        obj.put("alertType", alertType);
        obj.put("updatedAtMs", updatedAtMs);
        obj.put("expiresAtMs", expiresAtMs);
        return obj;
    }

    public static HotspotZone fromJson(JSONObject obj) throws JSONException {
        return new HotspotZone(
                obj.getString("id"),
                obj.getString("name"),
                obj.optString("areaTag", "My Pin"),
                obj.getDouble("latitude"),
                obj.getDouble("longitude"),
                obj.optDouble("intensity", 0.55),
                obj.optString("peakInfo", "Logged pickup spot"),
                obj.optBoolean("userLogged", true),
                obj.optInt("bookingCount", 1),
                obj.optDouble("totalFareLogged", 0.0),
                obj.optString("alertType", TYPE_DEMAND),
                obj.optLong("updatedAtMs", System.currentTimeMillis()),
                obj.optLong("expiresAtMs", 0L)
        );
    }
}
