package com.fancyskippers.riderapp.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Represents a daily rider expense (fuel, maintenance, food, mobile load, or other).
 */
public class ExpenseEntry {
    private final String id;
    private final String dateKey;
    private final long timestampMs;
    private final String category;
    private final double amount;
    private final String note;

    public ExpenseEntry(
            String id,
            String dateKey,
            long timestampMs,
            String category,
            double amount,
            String note
    ) {
        this.id = id;
        this.dateKey = dateKey;
        this.timestampMs = timestampMs;
        this.category = (category == null || category.trim().isEmpty()) ? "Fuel" : category.trim();
        this.amount = Math.max(0.0, amount);
        this.note = note == null ? "" : note.trim();
    }

    public String getId() {
        return id;
    }

    public String getDateKey() {
        return dateKey;
    }

    public long getTimestampMs() {
        return timestampMs;
    }

    public String getCategory() {
        return category;
    }

    public double getAmount() {
        return amount;
    }

    public String getNote() {
        return note;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("dateKey", dateKey);
        obj.put("timestampMs", timestampMs);
        obj.put("category", category);
        obj.put("amount", amount);
        obj.put("note", note);
        return obj;
    }

    public static ExpenseEntry fromJson(JSONObject obj) throws JSONException {
        return new ExpenseEntry(
                obj.getString("id"),
                obj.getString("dateKey"),
                obj.getLong("timestampMs"),
                obj.optString("category", "Fuel"),
                obj.getDouble("amount"),
                obj.optString("note", "")
        );
    }
}
