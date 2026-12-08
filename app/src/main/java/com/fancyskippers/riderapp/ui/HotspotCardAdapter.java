package com.fancyskippers.riderapp.ui;

import android.location.Location;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;
import com.fancyskippers.riderapp.R;
import com.fancyskippers.riderapp.model.HotspotZone;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Horizontal card strip showing nearest or highest-demand pickup zones and road alerts.
 */
public class HotspotCardAdapter extends RecyclerView.Adapter<HotspotCardAdapter.CardViewHolder> {

    public interface OnHotspotClickListener {
        void onHotspotClick(HotspotZone zone);
    }

    private final List<HotspotZone> items = new ArrayList<>();
    private final OnHotspotClickListener listener;
    @Nullable
    private Location userLocation;

    public HotspotCardAdapter(OnHotspotClickListener listener) {
        this.listener = listener;
    }

    public void submitData(List<HotspotZone> zones, @Nullable Location currentLocation) {
        this.userLocation = currentLocation;
        items.clear();
        items.addAll(zones);

        if (currentLocation != null) {
            Collections.sort(items, (a, b) -> {
                float distA = distanceMeters(currentLocation, a);
                float distB = distanceMeters(currentLocation, b);
                return Float.compare(distA, distB);
            });
        } else {
            Collections.sort(items, (a, b) -> {
                if (a.isUserLogged() != b.isUserLogged()) {
                    return a.isUserLogged() ? -1 : 1;
                }
                return Double.compare(b.getEffectiveIntensity(), a.getEffectiveIntensity());
            });
        }
        notifyDataSetChanged();
    }

    private static float distanceMeters(Location from, HotspotZone zone) {
        float[] results = new float[1];
        Location.distanceBetween(
                from.getLatitude(),
                from.getLongitude(),
                zone.getLatitude(),
                zone.getLongitude(),
                results
        );
        return results[0];
    }

    @NonNull
    @Override
    public CardViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_hotspot_card, parent, false);
        return new CardViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CardViewHolder holder, int position) {
        holder.bind(items.get(position), userLocation, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class CardViewHolder extends RecyclerView.ViewHolder {
        private final TextView badgeText;
        private final TextView distanceText;
        private final TextView nameText;
        private final TextView infoText;

        CardViewHolder(@NonNull View itemView) {
            super(itemView);
            badgeText = itemView.findViewById(R.id.hotspotBadgeText);
            distanceText = itemView.findViewById(R.id.hotspotDistanceText);
            nameText = itemView.findViewById(R.id.hotspotNameText);
            infoText = itemView.findViewById(R.id.hotspotInfoText);
        }

        void bind(HotspotZone zone, @Nullable Location currentLocation, OnHotspotClickListener listener) {
            if (zone.isRoadAlert()) {
                badgeText.setText(zone.getDemandTierLabel());
                badgeText.setBackgroundColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.angkas_blue_soft));
                badgeText.setTextColor(
                        ContextCompat.getColor(itemView.getContext(), R.color.navy_surface));
            } else {
                double eff = zone.getEffectiveIntensity();
                int pct = (int) Math.round(eff * 100.0);
                String prefix = zone.isUserLogged() ? "MY PIN • " : "";

                if (eff >= 0.85) {
                    badgeText.setText(prefix + "CRITICAL " + pct + "%");
                    badgeText.setBackgroundColor(
                            ContextCompat.getColor(itemView.getContext(), R.color.expense_red_soft));
                    badgeText.setTextColor(
                            ContextCompat.getColor(itemView.getContext(), R.color.expense_red));
                } else if (eff >= 0.65) {
                    badgeText.setText(prefix + "FAIR " + pct + "%");
                    badgeText.setBackgroundColor(
                            ContextCompat.getColor(itemView.getContext(), R.color.fair_orange_soft));
                    badgeText.setTextColor(
                            ContextCompat.getColor(itemView.getContext(), R.color.fair_orange));
                } else {
                    badgeText.setText(prefix + "FEW " + pct + "%");
                    badgeText.setBackgroundColor(
                            ContextCompat.getColor(itemView.getContext(), R.color.profit_green_soft));
                    badgeText.setTextColor(
                            ContextCompat.getColor(itemView.getContext(), R.color.profit_green));
                }
            }

            if (currentLocation != null) {
                float meters = distanceMeters(currentLocation, zone);
                if (meters < 1000f) {
                    distanceText.setText(String.format(Locale.US, "%.0f m", meters));
                } else {
                    distanceText.setText(String.format(Locale.US, "%.1f km", meters / 1000f));
                }
            } else {
                distanceText.setText(zone.getAreaTag());
            }

            nameText.setText(zone.getName());
            infoText.setText(zone.getPeakInfo());
            itemView.setOnClickListener(v -> listener.onHotspotClick(zone));
        }
    }
}
