package com.fancyskippers.riderapp.util;

import com.fancyskippers.riderapp.model.DailySummary;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Formatting helpers for Philippine Peso amounts, timestamps, and shareable daily summaries.
 */
public final class CurrencyFormatter {
    private static final DecimalFormat PESO_FORMAT;
    private static final ThreadLocal<SimpleDateFormat> DATE_KEY_FORMAT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("yyyy-MM-dd", Locale.US));
    private static final ThreadLocal<SimpleDateFormat> DISPLAY_DATE_FORMAT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("EEE, MMM d, yyyy", Locale.US));
    private static final ThreadLocal<SimpleDateFormat> TIME_FORMAT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("h:mm a", Locale.US));

    static {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        PESO_FORMAT = new DecimalFormat("#,##0.00", symbols);
    }

    private CurrencyFormatter() {
    }

    public static String formatPeso(double amount) {
        if (amount < 0) {
            return "-₱" + PESO_FORMAT.format(Math.abs(amount));
        }
        return "₱" + PESO_FORMAT.format(amount);
    }

    public static String todayDateKey() {
        return DATE_KEY_FORMAT.get().format(new Date());
    }

    public static String formatTime(long timestampMs) {
        return TIME_FORMAT.get().format(new Date(timestampMs));
    }

    public static String formatDisplayDate(String dateKey) {
        if (todayDateKey().equals(dateKey)) {
            return "Today (" + dateKey + ")";
        }
        try {
            Date parsed = DATE_KEY_FORMAT.get().parse(dateKey);
            if (parsed != null) {
                return DISPLAY_DATE_FORMAT.get().format(parsed);
            }
        } catch (ParseException ignored) {
            // Fall back to the raw key when parsing fails.
        }
        return dateKey;
    }

    public static String buildShareSummary(DailySummary summary, double dailyGoal) {
        int pct = dailyGoal > 0 ? (int) Math.round((summary.getNetProfit() / dailyGoal) * 100.0) : 0;
        return "Riders Helper Daily Summary - " + formatDisplayDate(summary.getDateKey()) + "\n"
                + "Trips Completed: " + summary.getRideCount() + "\n"
                + "Gross Fares: " + formatPeso(summary.getTotalGross()) + "\n"
                + "Commission Deducted: -" + formatPeso(summary.getTotalCommission()) + "\n"
                + "Tips & Bonuses: +" + formatPeso(summary.getTotalTips()) + "\n"
                + "Expenses: -" + formatPeso(summary.getTotalExpenses()) + "\n"
                + "Cash Collected: " + formatPeso(summary.getCashCollected()) + "\n"
                + "Cashless / Wallet: " + formatPeso(summary.getCashlessEarnings()) + "\n"
                + "Net Take-Home Profit: " + formatPeso(summary.getNetProfit())
                + " (" + pct + "% of " + formatPeso(dailyGoal) + " goal)";
    }
}
