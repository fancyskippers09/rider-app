package com.fancyskippers.riderapp.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Represents a booking demand hotspot or rider-logged pickup spot on the map.
 */
public class HotspotZone {
    private final String id;
    private final String name;
    private final String areaTag;
    private final double latitude;
    private final double longitude;
    private final double intensity;
    private final String peakInfo;
    private final boolean userLogged;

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
        this.id = id;
        this.name = name;
        this.areaTag = areaTag;
        this.latitude = latitude;
        this.longitude = longitude;
        this.intensity = Math.max(0.1, Math.min(1.0, intensity));
        this.peakInfo = peakInfo == null ? "" : peakInfo;
        this.userLogged = userLogged;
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

    public String getPeakInfo() {
        return peakInfo;
    }

    public boolean isUserLogged() {
        return userLogged;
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
        return obj;
    }

    public static HotspotZone fromJson(JSONObject obj) throws JSONException {
        return new HotspotZone(
                obj.getString("id"),
                obj.getString("name"),
                obj.optString("areaTag", "My Pin"),
                obj.getDouble("latitude"),
                obj.getDouble("longitude"),
                obj.optDouble("intensity", 0.85),
                obj.optString("peakInfo", "Logged pickup spot"),
                obj.optBoolean("userLogged", true)
        );
    }
}
