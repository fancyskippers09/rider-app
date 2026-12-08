package com.fancyskippers.riderapp.ui;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Point;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import com.fancyskippers.riderapp.model.HotspotZone;
import java.util.ArrayList;
import java.util.List;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.Projection;
import org.osmdroid.views.overlay.Overlay;

/**
 * Renders Red (critical), Orange (fair), and Green (few) booking heatmap zones on the MapView.
 */
public class HeatmapOverlay extends Overlay {

    private final List<HotspotZone> zones = new ArrayList<>();
    private final Paint heatPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Point screenPoint = new Point();

    public HeatmapOverlay() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.WHITE);
        strokePaint.setStrokeWidth(4f);
    }

    public void setZones(List<HotspotZone> newZones) {
        zones.clear();
        zones.addAll(newZones);
    }

    @Override
    public void draw(Canvas canvas, MapView mapView, boolean shadow) {
        if (shadow || zones.isEmpty()) {
            return;
        }
        Projection projection = mapView.getProjection();
        double zoom = mapView.getZoomLevelDouble();
        float baseRadius = (float) Math.max(40.0, Math.min(130.0, (zoom - 8.5) * 18.0));

        for (HotspotZone zone : zones) {
            projection.toPixels(new GeoPoint(zone.getLatitude(), zone.getLongitude()), screenPoint);
            float radius = baseRadius * (float) (0.7 + 0.6 * zone.getIntensity());

            int centerColor;
            int midColor;
            int pinColor;

            if (zone.getIntensity() >= 0.85) {
                // Critical bookings -> Red
                centerColor = Color.argb(195, 220, 38, 38);
                midColor = Color.argb(105, 239, 68, 68);
                pinColor = Color.rgb(220, 38, 38);
            } else if (zone.getIntensity() >= 0.65) {
                // Fair bookings -> Orange
                centerColor = Color.argb(180, 234, 88, 12);
                midColor = Color.argb(95, 251, 146, 60);
                pinColor = Color.rgb(234, 88, 12);
            } else {
                // Few bookings -> Green
                centerColor = Color.argb(165, 22, 163, 74);
                midColor = Color.argb(85, 74, 222, 128);
                pinColor = Color.rgb(22, 163, 74);
            }

            RadialGradient gradient = new RadialGradient(
                    screenPoint.x,
                    screenPoint.y,
                    radius,
                    new int[]{centerColor, midColor, Color.TRANSPARENT},
                    new float[]{0f, 0.55f, 1f},
                    Shader.TileMode.CLAMP
            );
            heatPaint.setShader(gradient);
            canvas.drawCircle(screenPoint.x, screenPoint.y, radius, heatPaint);

            // Personal pinned spots get a distinct blue center pin so the rider spots them quickly.
            dotPaint.setColor(zone.isUserLogged() ? Color.rgb(0, 149, 218) : pinColor);
            float dotRadius = zone.isUserLogged() ? 11f : 8f;
            canvas.drawCircle(screenPoint.x, screenPoint.y, dotRadius, dotPaint);
            canvas.drawCircle(screenPoint.x, screenPoint.y, dotRadius, strokePaint);
        }
    }
}
