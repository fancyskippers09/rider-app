package com.fancyskippers.riderapp.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import androidx.annotation.Nullable;
import com.fancyskippers.riderapp.model.CustomFeature;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.HotspotZone;
import com.fancyskippers.riderapp.model.RideEntry;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Local offline storage for Riders Helper trips, expenses, wallet credit, shift timer, and pins.
 */
public class RiderRepository {
    private static final String PREFS_NAME = "angkas_rider_earnings_prefs";
    private static final String KEY_RIDES = "rides_json";
    private static final String KEY_EXPENSES = "expenses_json";
    private static final String KEY_BOOKER_PINS = "booker_pins_json";
    private static final String KEY_UNDO_STACK = "undo_stack_json";
    private static final String KEY_COMMISSION_RATE = "commission_rate";
    private static final String KEY_DAILY_GOAL = "daily_goal";
    private static final String KEY_WALLET_BALANCE = "wallet_balance";
    private static final String KEY_WALLET_ENABLED = "wallet_enabled";
    private static final String KEY_SHIFT_START_MS = "shift_start_ms";
    private static final String KEY_FEAT_BUBBLE = "feat_bubble";
    private static final String KEY_FEAT_HEATMAP = "feat_heatmap";
    private static final String KEY_FEAT_SHIFT_TIMER = "feat_shift_timer";
    private static final String KEY_FEAT_QUICK_CALC = "feat_quick_calc";
    private static final String KEY_FEAT_AUTO_TAG_HEATMAP = "feat_auto_tag_heatmap";
    private static final String KEY_FEAT_MAP_ROTATION = "feat_map_rotation";
    private static final String KEY_FEAT_BOT = "feat_bot";
    private static final String KEY_MAP_THEME_MODE = "map_theme_mode";
    private static final String KEY_HEADING_UP_ENABLED = "heading_up_enabled";
    private static final String KEY_VOICE_ALERTS_ENABLED = "voice_alerts_enabled";
    private static final String KEY_AI_API_KEY = "ai_api_key";
    private static final String KEY_CUSTOM_FEATURES = "custom_features_json";
    private static final String KEY_LOW_WALLET_THRESHOLD = "low_wallet_threshold";
    private static final String KEY_QUICK_FUEL_AMOUNT = "quick_fuel_amount";
    private static final String KEY_DEFAULT_BUBBLE_FARE = "default_bubble_fare";

    public static final double DEFAULT_COMMISSION_RATE = 20.0;
    public static final double DEFAULT_DAILY_GOAL = 1500.0;
    public static final double LOW_WALLET_THRESHOLD = 100.0;
    public static final double DEFAULT_QUICK_FUEL = 100.0;
    public static final int DEFAULT_BUBBLE_FARE = 80;

    private final SharedPreferences prefs;

    public RiderRepository(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public double getCommissionRate() {
        return getDouble(KEY_COMMISSION_RATE, DEFAULT_COMMISSION_RATE);
    }

    public void setCommissionRate(double rate) {
        putDouble(KEY_COMMISSION_RATE, Math.max(0.0, Math.min(100.0, rate)));
    }

    public double getDailyGoal() {
        return getDouble(KEY_DAILY_GOAL, DEFAULT_DAILY_GOAL);
    }

    public void setDailyGoal(double goal) {
        putDouble(KEY_DAILY_GOAL, Math.max(0.0, goal));
    }

    public boolean isWalletEnabled() {
        return prefs.getBoolean(KEY_WALLET_ENABLED, false);
    }

    public void setWalletEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_WALLET_ENABLED, enabled).apply();
    }

    public double getWalletBalance() {
        return getDouble(KEY_WALLET_BALANCE, 0.0);
    }

    public void setWalletBalance(double balance) {
        putDouble(KEY_WALLET_BALANCE, balance);
    }

    public boolean isBubbleFeatureEnabled() {
        return prefs.getBoolean(KEY_FEAT_BUBBLE, true);
    }

    public void setBubbleFeatureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_BUBBLE, enabled).apply();
    }

    public boolean isHeatmapFeatureEnabled() {
        return prefs.getBoolean(KEY_FEAT_HEATMAP, true);
    }

    public void setHeatmapFeatureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_HEATMAP, enabled).apply();
    }

    public boolean isShiftTimerFeatureEnabled() {
        return prefs.getBoolean(KEY_FEAT_SHIFT_TIMER, true);
    }

    public void setShiftTimerFeatureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_SHIFT_TIMER, enabled).apply();
    }

    public boolean isQuickCalcFeatureEnabled() {
        return prefs.getBoolean(KEY_FEAT_QUICK_CALC, true);
    }

    public void setQuickCalcFeatureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_QUICK_CALC, enabled).apply();
    }

    public boolean isAutoTagHeatmapEnabled() {
        return prefs.getBoolean(KEY_FEAT_AUTO_TAG_HEATMAP, true);
    }

    public void setAutoTagHeatmapEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_AUTO_TAG_HEATMAP, enabled).apply();
    }

    public boolean isMapRotationEnabled() {
        return prefs.getBoolean(KEY_FEAT_MAP_ROTATION, true);
    }

    public void setMapRotationEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_MAP_ROTATION, enabled).apply();
    }

    public double getLowWalletThreshold() {
        return getDouble(KEY_LOW_WALLET_THRESHOLD, LOW_WALLET_THRESHOLD);
    }

    public void setLowWalletThreshold(double threshold) {
        putDouble(KEY_LOW_WALLET_THRESHOLD, Math.max(0.0, threshold));
    }

    public double getQuickFuelAmount() {
        return getDouble(KEY_QUICK_FUEL_AMOUNT, DEFAULT_QUICK_FUEL);
    }

    public void setQuickFuelAmount(double amount) {
        putDouble(KEY_QUICK_FUEL_AMOUNT, Math.max(10.0, amount));
    }

    public int getDefaultBubbleFare() {
        return prefs.getInt(KEY_DEFAULT_BUBBLE_FARE, DEFAULT_BUBBLE_FARE);
    }

    public void setDefaultBubbleFare(int fare) {
        prefs.edit().putInt(KEY_DEFAULT_BUBBLE_FARE, Math.max(20, fare)).apply();
    }

    public boolean isBotFeatureEnabled() {
        return prefs.getBoolean(KEY_FEAT_BOT, true);
    }

    public void setBotFeatureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FEAT_BOT, enabled).apply();
    }

    public String getMapThemeMode() {
        return prefs.getString(KEY_MAP_THEME_MODE, "AUTO");
    }

    public void setMapThemeMode(String mode) {
        prefs.edit().putString(KEY_MAP_THEME_MODE, mode).apply();
    }

    public boolean isHeadingUpEnabled() {
        return prefs.getBoolean(KEY_HEADING_UP_ENABLED, false);
    }

    public void setHeadingUpEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_HEADING_UP_ENABLED, enabled).apply();
    }

    public boolean isVoiceAlertsEnabled() {
        return prefs.getBoolean(KEY_VOICE_ALERTS_ENABLED, false);
    }

    public void setVoiceAlertsEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_VOICE_ALERTS_ENABLED, enabled).apply();
    }

    public String getAiApiKey() {
        return prefs.getString(KEY_AI_API_KEY, "").trim();
    }

    public void setAiApiKey(String key) {
        prefs.edit().putString(KEY_AI_API_KEY, key == null ? "" : key.trim()).apply();
    }

    public void topUpWallet(double amount) {
        setWalletEnabled(true);
        setWalletBalance(getWalletBalance() + Math.max(0.0, amount));
    }

    public boolean isShiftActive() {
        return getShiftStartMs() > 0L;
    }

    public long getShiftStartMs() {
        return prefs.getLong(KEY_SHIFT_START_MS, 0L);
    }

    public void startShift() {
        prefs.edit().putLong(KEY_SHIFT_START_MS, System.currentTimeMillis()).apply();
    }

    public void stopShift() {
        prefs.edit().putLong(KEY_SHIFT_START_MS, 0L).apply();
    }

    public long getShiftElapsedMs() {
        long start = getShiftStartMs();
        return start > 0L ? Math.max(0L, System.currentTimeMillis() - start) : 0L;
    }

    public List<RideEntry> getAllRides() {
        List<RideEntry> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_RIDES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                result.add(RideEntry.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
        }
        Collections.sort(result, (a, b) -> Long.compare(b.getTimestampMs(), a.getTimestampMs()));
        return result;
    }

    public List<RideEntry> getRidesForDate(String dateKey) {
        List<RideEntry> filtered = new ArrayList<>();
        for (RideEntry entry : getAllRides()) {
            if (dateKey.equals(entry.getDateKey())) {
                filtered.add(entry);
            }
        }
        return filtered;
    }

    public void addRide(RideEntry entry) {
        List<RideEntry> all = getAllRides();
        all.add(0, entry);
        saveRides(all);
        adjustWalletForRide(entry, -1.0);
        pushUndoItem("ride", entry.getId(), "Ride " + CurrencyFormatter.formatPeso(entry.getGrossFare()));
    }

    public void updateRide(RideEntry updated) {
        List<RideEntry> all = getAllRides();
        for (int i = 0; i < all.size(); i++) {
            RideEntry existing = all.get(i);
            if (existing.getId().equals(updated.getId())) {
                adjustWalletForRide(existing, 1.0);
                all.set(i, updated);
                adjustWalletForRide(updated, -1.0);
                saveRides(all);
                return;
            }
        }
    }

    public void deleteRide(String rideId) {
        List<RideEntry> all = getAllRides();
        List<RideEntry> kept = new ArrayList<>();
        for (RideEntry entry : all) {
            if (entry.getId().equals(rideId)) {
                adjustWalletForRide(entry, 1.0);
            } else {
                kept.add(entry);
            }
        }
        saveRides(kept);
    }

    public List<ExpenseEntry> getAllExpenses() {
        List<ExpenseEntry> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_EXPENSES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                result.add(ExpenseEntry.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
        }
        Collections.sort(result, (a, b) -> Long.compare(b.getTimestampMs(), a.getTimestampMs()));
        return result;
    }

    public List<ExpenseEntry> getExpensesForDate(String dateKey) {
        List<ExpenseEntry> filtered = new ArrayList<>();
        for (ExpenseEntry entry : getAllExpenses()) {
            if (dateKey.equals(entry.getDateKey())) {
                filtered.add(entry);
            }
        }
        return filtered;
    }

    public void addExpense(ExpenseEntry entry) {
        List<ExpenseEntry> all = getAllExpenses();
        all.add(0, entry);
        saveExpenses(all);
        pushUndoItem("expense", entry.getId(), entry.getCategory() + " " + CurrencyFormatter.formatPeso(entry.getAmount()));
    }

    public void updateExpense(ExpenseEntry updated) {
        List<ExpenseEntry> all = getAllExpenses();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getId().equals(updated.getId())) {
                all.set(i, updated);
                saveExpenses(all);
                return;
            }
        }
    }

    public void deleteExpense(String expenseId) {
        List<ExpenseEntry> all = getAllExpenses();
        List<ExpenseEntry> kept = new ArrayList<>();
        for (ExpenseEntry entry : all) {
            if (!entry.getId().equals(expenseId)) {
                kept.add(entry);
            }
        }
        saveExpenses(kept);
    }

    public boolean canUndo() {
        try {
            return new JSONArray(prefs.getString(KEY_UNDO_STACK, "[]")).length() > 0;
        } catch (JSONException e) {
            return false;
        }
    }

    @Nullable
    public String undoLastAction() {
        try {
            JSONArray stack = new JSONArray(prefs.getString(KEY_UNDO_STACK, "[]"));
            if (stack.length() == 0) {
                return null;
            }
            JSONObject top = stack.getJSONObject(stack.length() - 1);
            JSONArray next = new JSONArray();
            for (int i = 0; i < stack.length() - 1; i++) {
                next.put(stack.getJSONObject(i));
            }
            prefs.edit().putString(KEY_UNDO_STACK, next.toString()).apply();

            String type = top.optString("type");
            String id = top.optString("id");
            String label = top.optString("label", "entry");
            if ("ride".equals(type)) {
                deleteRide(id);
            } else if ("expense".equals(type)) {
                deleteExpense(id);
            }
            return label;
        } catch (JSONException e) {
            return null;
        }
    }

    public void clearDate(String dateKey) {
        List<RideEntry> keptRides = new ArrayList<>();
        for (RideEntry entry : getAllRides()) {
            if (dateKey.equals(entry.getDateKey())) {
                adjustWalletForRide(entry, 1.0);
            } else {
                keptRides.add(entry);
            }
        }
        saveRides(keptRides);

        List<ExpenseEntry> keptExpenses = new ArrayList<>();
        for (ExpenseEntry entry : getAllExpenses()) {
            if (!dateKey.equals(entry.getDateKey())) {
                keptExpenses.add(entry);
            }
        }
        saveExpenses(keptExpenses);
    }

    public DailySummary calculateSummary(String dateKey) {
        List<RideEntry> rides = getRidesForDate(dateKey);
        List<ExpenseEntry> expenses = getExpensesForDate(dateKey);

        double gross = 0.0;
        double commission = 0.0;
        double tips = 0.0;
        double cash = 0.0;
        double cashless = 0.0;

        for (RideEntry ride : rides) {
            gross += ride.getGrossFare();
            commission += ride.getCommissionAmount();
            tips += ride.getTip();
            if (RideEntry.PAYMENT_CASH.equals(ride.getPaymentMethod())) {
                cash += ride.getGrossFare() + ride.getTip();
            } else {
                cashless += ride.getNetEarnings();
            }
        }

        double totalExpenses = 0.0;
        for (ExpenseEntry expense : expenses) {
            totalExpenses += expense.getAmount();
        }

        return new DailySummary(
                dateKey,
                rides.size(),
                gross,
                commission,
                tips,
                totalExpenses,
                cash,
                cashless
        );
    }

    public List<DailySummary> getAllDaySummaries() {
        Set<String> dateKeys = new HashSet<>();
        for (RideEntry ride : getAllRides()) {
            dateKeys.add(ride.getDateKey());
        }
        for (ExpenseEntry expense : getAllExpenses()) {
            dateKeys.add(expense.getDateKey());
        }
        List<String> sortedKeys = new ArrayList<>(dateKeys);
        Collections.sort(sortedKeys, Comparator.reverseOrder());

        List<DailySummary> summaries = new ArrayList<>();
        for (String key : sortedKeys) {
            summaries.add(calculateSummary(key));
        }
        return summaries;
    }

    public List<HotspotZone> getBookerPins() {
        List<HotspotZone> pins = new ArrayList<>();
        boolean pruned = false;
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_BOOKER_PINS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                HotspotZone zone = HotspotZone.fromJson(array.getJSONObject(i));
                if (zone.isExpired()) {
                    pruned = true;
                } else {
                    pins.add(zone);
                }
            }
        } catch (JSONException ignored) {
        }
        if (pruned) {
            saveBookerPins(pins);
        }
        return pins;
    }

    public void addBookerPin(HotspotZone pin) {
        List<HotspotZone> all = getBookerPins();
        all.add(0, pin);
        saveBookerPins(all);
    }

    /**
     * Records a pickup from a real ride; merges with any user pin within 250m and scales demand tier.
     */
    public void recordRidePickupSpot(String spotName, double lat, double lon, double fare) {
        List<HotspotZone> all = getBookerPins();
        float[] dist = new float[1];
        for (int i = 0; i < all.size(); i++) {
            HotspotZone existing = all.get(i);
            if (!HotspotZone.TYPE_DEMAND.equals(existing.getAlertType())) {
                continue;
            }
            Location.distanceBetween(lat, lon, existing.getLatitude(), existing.getLongitude(), dist);
            if (dist[0] <= 250f) {
                int nextCount = existing.getBookingCount() + 1;
                double nextFareTotal = existing.getTotalFareLogged() + Math.max(0.0, fare);
                double nextIntensity = intensityForBookings(nextCount);
                String info = nextCount + " logged bookings • Avg "
                        + CurrencyFormatter.formatPeso(nextFareTotal / nextCount);
                all.set(i, new HotspotZone(
                        existing.getId(),
                        existing.getName(),
                        "My Pickup Hub",
                        existing.getLatitude(),
                        existing.getLongitude(),
                        nextIntensity,
                        info,
                        true,
                        nextCount,
                        nextFareTotal
                ));
                saveBookerPins(all);
                return;
            }
        }

        String label = (spotName == null || spotName.trim().isEmpty()) ? "Pickup Spot" : spotName.trim();
        String info = "1 logged booking" + (fare > 0 ? " • " + CurrencyFormatter.formatPeso(fare) : "");
        all.add(0, new HotspotZone(
                UUID.randomUUID().toString(),
                label,
                "My Pickup Hub",
                lat,
                lon,
                intensityForBookings(1),
                info,
                true,
                1,
                Math.max(0.0, fare)
        ));
        saveBookerPins(all);
    }

    public void deleteBookerPin(String pinId) {
        List<HotspotZone> all = getBookerPins();
        List<HotspotZone> kept = new ArrayList<>();
        for (HotspotZone zone : all) {
            if (!zone.getId().equals(pinId)) {
                kept.add(zone);
            }
        }
        saveBookerPins(kept);
    }

    public String exportBackupJson() throws JSONException {
        JSONObject root = new JSONObject();
        root.put("version", 1);
        root.put("commissionRate", getCommissionRate());
        root.put("dailyGoal", getDailyGoal());
        root.put("walletEnabled", isWalletEnabled());
        root.put("walletBalance", getWalletBalance());
        root.put("rides", new JSONArray(prefs.getString(KEY_RIDES, "[]")));
        root.put("expenses", new JSONArray(prefs.getString(KEY_EXPENSES, "[]")));
        root.put("bookerPins", new JSONArray(prefs.getString(KEY_BOOKER_PINS, "[]")));
        root.put("customFeatures", new JSONArray(prefs.getString(KEY_CUSTOM_FEATURES, "[]")));
        return root.toString(2);
    }

    public void importBackupJson(String json) throws JSONException {
        JSONObject root = new JSONObject(json);
        setCommissionRate(root.optDouble("commissionRate", DEFAULT_COMMISSION_RATE));
        setDailyGoal(root.optDouble("dailyGoal", DEFAULT_DAILY_GOAL));
        setWalletEnabled(root.optBoolean("walletEnabled", false));
        setWalletBalance(root.optDouble("walletBalance", 0.0));

        JSONArray rides = root.optJSONArray("rides");
        JSONArray expenses = root.optJSONArray("expenses");
        JSONArray pins = root.optJSONArray("bookerPins");
        JSONArray custom = root.optJSONArray("customFeatures");

        prefs.edit()
                .putString(KEY_RIDES, rides != null ? rides.toString() : "[]")
                .putString(KEY_EXPENSES, expenses != null ? expenses.toString() : "[]")
                .putString(KEY_BOOKER_PINS, pins != null ? pins.toString() : "[]")
                .putString(KEY_CUSTOM_FEATURES, custom != null ? custom.toString() : "[]")
                .putString(KEY_UNDO_STACK, "[]")
                .apply();
    }

    public List<CustomFeature> getCustomFeatures() {
        List<CustomFeature> features = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_CUSTOM_FEATURES, "[]"));
            for (int i = 0; i < array.length(); i++) {
                features.add(CustomFeature.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
        }
        return features;
    }

    public void addCustomFeature(CustomFeature feature) {
        List<CustomFeature> all = getCustomFeatures();
        all.add(feature);
        saveCustomFeatures(all);
    }

    public void updateCustomFeature(CustomFeature updated) {
        List<CustomFeature> all = getCustomFeatures();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).getId().equals(updated.getId())) {
                all.set(i, updated);
                saveCustomFeatures(all);
                return;
            }
        }
    }

    public void deleteCustomFeature(String id) {
        List<CustomFeature> all = getCustomFeatures();
        List<CustomFeature> kept = new ArrayList<>();
        for (CustomFeature feature : all) {
            if (!feature.getId().equals(id)) {
                kept.add(feature);
            }
        }
        saveCustomFeatures(kept);
    }

    private void saveCustomFeatures(List<CustomFeature> features) {
        JSONArray array = new JSONArray();
        for (CustomFeature feature : features) {
            try {
                array.put(feature.toJson());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_CUSTOM_FEATURES, array.toString()).apply();
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("Type,Date,Time,CategoryOrMethod,GrossOrAmount,Commission,Tip,Net,Note\n");
        for (RideEntry ride : getAllRides()) {
            sb.append("RIDE,")
                    .append(csvEscape(ride.getDateKey())).append(",")
                    .append(csvEscape(CurrencyFormatter.formatTime(ride.getTimestampMs()))).append(",")
                    .append(csvEscape(ride.getPaymentMethod())).append(",")
                    .append(String.format(Locale.US, "%.2f", ride.getGrossFare())).append(",")
                    .append(String.format(Locale.US, "%.2f", ride.getCommissionAmount())).append(",")
                    .append(String.format(Locale.US, "%.2f", ride.getTip())).append(",")
                    .append(String.format(Locale.US, "%.2f", ride.getNetEarnings())).append(",")
                    .append(csvEscape(ride.getNote()))
                    .append("\n");
        }
        for (ExpenseEntry exp : getAllExpenses()) {
            sb.append("EXPENSE,")
                    .append(csvEscape(exp.getDateKey())).append(",")
                    .append(csvEscape(CurrencyFormatter.formatTime(exp.getTimestampMs()))).append(",")
                    .append(csvEscape(exp.getCategory())).append(",")
                    .append(String.format(Locale.US, "%.2f", exp.getAmount())).append(",0.00,0.00,")
                    .append(String.format(Locale.US, "-%.2f", exp.getAmount())).append(",")
                    .append(csvEscape(exp.getNote()))
                    .append("\n");
        }
        return sb.toString();
    }

    private static double intensityForBookings(int count) {
        if (count >= 6) {
            return 0.93;
        }
        if (count >= 3) {
            return 0.74;
        }
        return 0.50;
    }

    private void adjustWalletForRide(RideEntry entry, double sign) {
        if (!isWalletEnabled()) {
            return;
        }
        if (RideEntry.PAYMENT_CASH.equals(entry.getPaymentMethod())) {
            setWalletBalance(getWalletBalance() + (sign * entry.getCommissionAmount()));
        }
    }

    private void pushUndoItem(String type, String id, String label) {
        try {
            JSONArray stack = new JSONArray(prefs.getString(KEY_UNDO_STACK, "[]"));
            JSONObject item = new JSONObject();
            item.put("type", type);
            item.put("id", id);
            item.put("label", label);
            stack.put(item);
            if (stack.length() > 10) {
                JSONArray trimmed = new JSONArray();
                for (int i = stack.length() - 10; i < stack.length(); i++) {
                    trimmed.put(stack.getJSONObject(i));
                }
                stack = trimmed;
            }
            prefs.edit().putString(KEY_UNDO_STACK, stack.toString()).apply();
        } catch (JSONException ignored) {
        }
    }

    private static String csvEscape(String value) {
        if (value == null) {
            return "";
        }
        String clean = value.replace("\"", "\"\"");
        return "\"" + clean + "\"";
    }

    private double getDouble(String key, double fallback) {
        return Double.longBitsToDouble(prefs.getLong(key, Double.doubleToRawLongBits(fallback)));
    }

    private void putDouble(String key, double value) {
        prefs.edit().putLong(key, Double.doubleToRawLongBits(value)).apply();
    }

    private void saveRides(List<RideEntry> rides) {
        JSONArray array = new JSONArray();
        for (RideEntry entry : rides) {
            try {
                array.put(entry.toJson());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_RIDES, array.toString()).apply();
    }

    private void saveExpenses(List<ExpenseEntry> expenses) {
        JSONArray array = new JSONArray();
        for (ExpenseEntry entry : expenses) {
            try {
                array.put(entry.toJson());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_EXPENSES, array.toString()).apply();
    }

    private void saveBookerPins(List<HotspotZone> pins) {
        JSONArray array = new JSONArray();
        for (HotspotZone zone : pins) {
            try {
                array.put(zone.toJson());
            } catch (JSONException ignored) {
            }
        }
        prefs.edit().putString(KEY_BOOKER_PINS, array.toString()).apply();
    }
}
