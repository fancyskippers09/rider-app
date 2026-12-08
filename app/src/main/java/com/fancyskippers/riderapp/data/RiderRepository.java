package com.fancyskippers.riderapp.data;

import android.content.Context;
import android.content.SharedPreferences;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.HotspotZone;
import com.fancyskippers.riderapp.model.RideEntry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;

/**
 * Local offline storage for Angkas rider trips, expenses, and calculator preferences.
 */
public class RiderRepository {
    private static final String PREFS_NAME = "angkas_rider_earnings_prefs";
    private static final String KEY_RIDES = "rides_json";
    private static final String KEY_EXPENSES = "expenses_json";
    private static final String KEY_BOOKER_PINS = "booker_pins_json";
    private static final String KEY_COMMISSION_RATE = "commission_rate";
    private static final String KEY_DAILY_GOAL = "daily_goal";

    public static final double DEFAULT_COMMISSION_RATE = 20.0;
    public static final double DEFAULT_DAILY_GOAL = 1500.0;

    private final SharedPreferences prefs;

    public RiderRepository(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public double getCommissionRate() {
        return Double.longBitsToDouble(
                prefs.getLong(KEY_COMMISSION_RATE, Double.doubleToRawLongBits(DEFAULT_COMMISSION_RATE))
        );
    }

    public void setCommissionRate(double rate) {
        double clamped = Math.max(0.0, Math.min(100.0, rate));
        prefs.edit().putLong(KEY_COMMISSION_RATE, Double.doubleToRawLongBits(clamped)).apply();
    }

    public double getDailyGoal() {
        return Double.longBitsToDouble(
                prefs.getLong(KEY_DAILY_GOAL, Double.doubleToRawLongBits(DEFAULT_DAILY_GOAL))
        );
    }

    public void setDailyGoal(double goal) {
        double clamped = Math.max(0.0, goal);
        prefs.edit().putLong(KEY_DAILY_GOAL, Double.doubleToRawLongBits(clamped)).apply();
    }

    public List<RideEntry> getAllRides() {
        List<RideEntry> result = new ArrayList<>();
        String raw = prefs.getString(KEY_RIDES, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                result.add(RideEntry.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
            // Return whatever parsed cleanly.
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
    }

    public void deleteRide(String rideId) {
        List<RideEntry> all = getAllRides();
        List<RideEntry> kept = new ArrayList<>();
        for (RideEntry entry : all) {
            if (!entry.getId().equals(rideId)) {
                kept.add(entry);
            }
        }
        saveRides(kept);
    }

    public List<ExpenseEntry> getAllExpenses() {
        List<ExpenseEntry> result = new ArrayList<>();
        String raw = prefs.getString(KEY_EXPENSES, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                result.add(ExpenseEntry.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
            // Return whatever parsed cleanly.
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

    public void clearDate(String dateKey) {
        List<RideEntry> keptRides = new ArrayList<>();
        for (RideEntry entry : getAllRides()) {
            if (!dateKey.equals(entry.getDateKey())) {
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
        String raw = prefs.getString(KEY_BOOKER_PINS, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                pins.add(HotspotZone.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
        }
        return pins;
    }

    public void addBookerPin(HotspotZone pin) {
        List<HotspotZone> all = getBookerPins();
        all.add(0, pin);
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
}
