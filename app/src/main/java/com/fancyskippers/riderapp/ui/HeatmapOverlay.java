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
 * Renders Red/Orange/Green demand heat zones and distinct road-alert pins on the MapView.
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

            if (zone.isRoadAlert()) {
                int alertColor = resolveAlertColor(zone.getAlertType());
                dotPaint.setColor(alertColor);
                canvas.drawCircle(screenPoint.x, screenPoint.y, 12f, dotPaint);
                canvas.drawCircle(screenPoint.x, screenPoint.y, 12f, strokePaint);
                continue;
            }

            double eff = zone.getEffectiveIntensity();
            float radius = baseRadius * (float) (0.7 + 0.6 * eff);

            int centerColor;
            int midColor;
            int pinColor;

            if (eff >= 0.85) {
                centerColor = Color.argb(195, 220, 38, 38);
                midColor = Color.argb(105, 239, 68, 68);
                pinColor = Color.rgb(220, 38, 38);
            } else if (eff >= 0.65) {
                centerColor = Color.argb(180, 234, 88, 12);
                midColor = Color.argb(95, 251, 146, 60);
                pinColor = Color.rgb(234, 88, 12);
            } else {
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

            dotPaint.setColor(zone.isUserLogged() ? Color.rgb(0, 149, 218) : pinColor);
            float dotRadius = zone.isUserLogged() ? 11f : 8f;
            canvas.drawCircle(screenPoint.x, screenPoint.y, dotRadius, dotPaint);
            canvas.drawCircle(screenPoint.x, screenPoint.y, dotRadius, strokePaint);
        }
    }

    private static int resolveAlertColor(String alertType) {
        if (HotspotZone.TYPE_TRAFFIC.equals(alertType)) {
            return Color.rgb(185, 28, 28);
        }
        if (HotspotZone.TYPE_FLOOD.equals(alertType)) {
            return Color.rgb(37, 99, 235);
        }
        if (HotspotZone.TYPE_GAS.equals(alertType)) {
            return Color.rgb(245, 158, 11);
        }
        return Color.rgb(13, 148, 136);
    }
}
