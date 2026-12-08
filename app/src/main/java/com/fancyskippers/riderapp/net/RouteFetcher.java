package com.fancyskippers.riderapp.net;

import android.location.Location;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

/**
 * Fetches road route previews via OSRM with an offline straight-line fallback.
 */
public final class RouteFetcher {

    public static class RouteResult {
        public final List<GeoPoint> points;
        public final double distanceMeters;
        public final double durationSeconds;
        public final boolean roadMatched;

        public RouteResult(
                List<GeoPoint> points,
                double distanceMeters,
                double durationSeconds,
                boolean roadMatched
        ) {
            this.points = points;
            this.distanceMeters = distanceMeters;
            this.durationSeconds = durationSeconds;
            this.roadMatched = roadMatched;
        }
    }

    private RouteFetcher() {
    }

    public static RouteResult fetchRoute(GeoPoint start, GeoPoint end) {
        HttpURLConnection conn = null;
        try {
            String urlStr = String.format(
                    Locale.US,
                    "https://router.project-osrm.org/route/v1/driving/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson",
                    start.getLongitude(),
                    start.getLatitude(),
                    end.getLongitude(),
                    end.getLatitude()
            );
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(4500);
            conn.setReadTimeout(4500);
            conn.setRequestProperty("User-Agent", "RidersHelper/1.8");

            if (conn.getResponseCode() == 200) {
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                JSONObject json = new JSONObject(sb.toString());
                JSONArray routes = json.optJSONArray("routes");
                if (routes != null && routes.length() > 0) {
                    JSONObject route = routes.getJSONObject(0);
                    double dist = route.optDouble("distance", 0.0);
                    double dur = route.optDouble("duration", 0.0);
                    JSONArray coords = route.getJSONObject("geometry").getJSONArray("coordinates");
                    List<GeoPoint> pts = new ArrayList<>();
                    for (int i = 0; i < coords.length(); i++) {
                        JSONArray c = coords.getJSONArray(i);
                        pts.add(new GeoPoint(c.getDouble(1), c.getDouble(0)));
                    }
                    if (pts.size() >= 2) {
                        return new RouteResult(pts, dist, dur, true);
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }

        // Fallback: straight line + estimated 25 km/h rider speed.
        float[] distArr = new float[1];
        Location.distanceBetween(
                start.getLatitude(), start.getLongitude(),
                end.getLatitude(), end.getLongitude(),
                distArr
        );
        List<GeoPoint> fallback = new ArrayList<>();
        fallback.add(start);
        fallback.add(end);
        double etaSec = (distArr[0] / 1000.0) / 25.0 * 3600.0;
        return new RouteResult(fallback, distArr[0], etaSec, false);
    }
}
