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
 * Renders glowing heatmap zones and hotspot pins over an OpenStreetMap MapView.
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
        float baseRadius = (float) Math.max(42.0, Math.min(130.0, (zoom - 8.5) * 18.0));

        for (HotspotZone zone : zones) {
            projection.toPixels(new GeoPoint(zone.getLatitude(), zone.getLongitude()), screenPoint);
            float radius = baseRadius * (float) (0.7 + 0.6 * zone.getIntensity());

            int centerColor;
            int midColor;
            if (zone.isUserLogged()) {
                centerColor = Color.argb(190, 0, 149, 218);
                midColor = Color.argb(95, 56, 189, 248);
            } else if (zone.getIntensity() >= 0.85) {
                centerColor = Color.argb(195, 220, 38, 38);
                midColor = Color.argb(110, 249, 115, 22);
            } else if (zone.getIntensity() >= 0.72) {
                centerColor = Color.argb(175, 249, 115, 22);
                midColor = Color.argb(95, 250, 204, 21);
            } else {
                centerColor = Color.argb(150, 234, 179, 8);
                midColor = Color.argb(75, 163, 230, 53);
            }

            RadialGradient gradient = new RadialGradient(
                    screenPoint.x,
                    screenPoint.y,
                    radius,
                    new int[]{centerColor, midColor, Color.TRANSPARENT},
                    new float[]{0f, 0.52f, 1f},
                    Shader.TileMode.CLAMP
            );
            heatPaint.setShader(gradient);
            canvas.drawCircle(screenPoint.x, screenPoint.y, radius, heatPaint);

            dotPaint.setColor(zone.isUserLogged()
                    ? Color.rgb(0, 149, 218)
                    : (zone.getIntensity() >= 0.85 ? Color.rgb(220, 38, 38) : Color.rgb(234, 88, 12)));
            canvas.drawCircle(screenPoint.x, screenPoint.y, zone.isUserLogged() ? 11f : 8f, dotPaint);
            canvas.drawCircle(screenPoint.x, screenPoint.y, zone.isUserLogged() ? 11f : 8f, strokePaint);
        }
    }
}
