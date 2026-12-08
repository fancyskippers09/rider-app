package com.fancyskippers.riderapp.model;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Represents a single completed ride entry logged by the rider.
 */
public class RideEntry {
    public static final String PAYMENT_CASH = "CASH";
    public static final String PAYMENT_CASHLESS = "CASHLESS";

    private final String id;
    private final String dateKey;
    private final long timestampMs;
    private final double grossFare;
    private final double tip;
    private final double commissionRate;
    private final String paymentMethod;
    private final String note;
    private final String screenshotPath;

    public RideEntry(
            String id,
            String dateKey,
            long timestampMs,
            double grossFare,
            double tip,
            double commissionRate,
            String paymentMethod,
            String note
    ) {
        this(id, dateKey, timestampMs, grossFare, tip, commissionRate, paymentMethod, note, "");
    }

    public RideEntry(
            String id,
            String dateKey,
            long timestampMs,
            double grossFare,
            double tip,
            double commissionRate,
            String paymentMethod,
            String note,
            String screenshotPath
    ) {
        this.id = id;
        this.dateKey = dateKey;
        this.timestampMs = timestampMs;
        this.grossFare = Math.max(0.0, grossFare);
        this.tip = Math.max(0.0, tip);
        this.commissionRate = Math.max(0.0, Math.min(100.0, commissionRate));
        this.paymentMethod = PAYMENT_CASHLESS.equals(paymentMethod) ? PAYMENT_CASHLESS : PAYMENT_CASH;
        this.note = note == null ? "" : note.trim();
        this.screenshotPath = screenshotPath == null ? "" : screenshotPath.trim();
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

    public double getGrossFare() {
        return grossFare;
    }

    public double getTip() {
        return tip;
    }

    public double getCommissionRate() {
        return commissionRate;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public String getNote() {
        return note;
    }

    public String getScreenshotPath() {
        return screenshotPath;
    }

    public boolean hasScreenshot() {
        return screenshotPath != null && !screenshotPath.isEmpty();
    }

    /** Platform commission deducted from the gross fare. */
    public double getCommissionAmount() {
        return grossFare * (commissionRate / 100.0);
    }

    /** Rider net earnings for this trip (gross minus commission, plus full tip). */
    public double getNetEarnings() {
        return (grossFare - getCommissionAmount()) + tip;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("dateKey", dateKey);
        obj.put("timestampMs", timestampMs);
        obj.put("grossFare", grossFare);
        obj.put("tip", tip);
        obj.put("commissionRate", commissionRate);
        obj.put("paymentMethod", paymentMethod);
        obj.put("note", note);
        if (!screenshotPath.isEmpty()) {
            obj.put("screenshotPath", screenshotPath);
        }
        return obj;
    }

    public static RideEntry fromJson(JSONObject obj) throws JSONException {
        return new RideEntry(
                obj.getString("id"),
                obj.getString("dateKey"),
                obj.getLong("timestampMs"),
                obj.getDouble("grossFare"),
                obj.optDouble("tip", 0.0),
                obj.optDouble("commissionRate", 20.0),
                obj.optString("paymentMethod", PAYMENT_CASH),
                obj.optString("note", ""),
                obj.optString("screenshotPath", "")
        );
    }
}
