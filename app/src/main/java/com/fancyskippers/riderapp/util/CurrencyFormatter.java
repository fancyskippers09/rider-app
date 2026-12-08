package com.fancyskippers.riderapp.util;

import com.fancyskippers.riderapp.model.DailySummary;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Formatting helpers for Philippine Peso amounts, shift durations, timestamps, and summaries.
 */
public final class CurrencyFormatter {
    private static final DecimalFormat PESO_FORMAT;
    private static final ThreadLocal<SimpleDateFormat> DATE_KEY_FORMAT =
            new ThreadLocal<SimpleDateFormat>() {
                @Override
                protected SimpleDateFormat initialValue() {
                    return new SimpleDateFormat("yyyy-MM-dd", Locale.US);
                }
            };
    private static final ThreadLocal<SimpleDateFormat> DISPLAY_DATE_FORMAT =
            new ThreadLocal<SimpleDateFormat>() {
                @Override
                protected SimpleDateFormat initialValue() {
                    return new SimpleDateFormat("EEE, MMM d, yyyy", Locale.US);
                }
            };
    private static final ThreadLocal<SimpleDateFormat> TIME_FORMAT =
            new ThreadLocal<SimpleDateFormat>() {
                @Override
                protected SimpleDateFormat initialValue() {
                    return new SimpleDateFormat("h:mm a", Locale.US);
                }
            };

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

    public static String formatDuration(long elapsedMs) {
        long totalMinutes = Math.max(0L, elapsedMs / 60_000L);
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0) {
            return String.format(Locale.US, "%dh %02dm", hours, minutes);
        }
        return String.format(Locale.US, "%dm", minutes);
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
        }
        return dateKey;
    }

    public static String buildShareSummary(
            DailySummary summary,
            double dailyGoal,
            boolean walletEnabled,
            double walletBalance
    ) {
        int pct = dailyGoal > 0 ? (int) Math.round((summary.getNetProfit() / dailyGoal) * 100.0) : 0;
        StringBuilder sb = new StringBuilder();
        sb.append("Riders Helper Daily Summary - ").append(formatDisplayDate(summary.getDateKey())).append("\n")
                .append("Trips Completed: ").append(summary.getRideCount()).append("\n")
                .append("Gross Fares: ").append(formatPeso(summary.getTotalGross())).append("\n")
                .append("Commission Deducted: -").append(formatPeso(summary.getTotalCommission())).append("\n")
                .append("Tips & Bonuses: +").append(formatPeso(summary.getTotalTips())).append("\n")
                .append("Expenses: -").append(formatPeso(summary.getTotalExpenses())).append("\n")
                .append("Cash in Pocket: ").append(formatPeso(summary.getCashInPocket())).append("\n")
                .append("Cashless / Wallet: ").append(formatPeso(summary.getCashlessEarnings())).append("\n");
        if (walletEnabled) {
            sb.append("Rider Wallet Credit: ").append(formatPeso(walletBalance)).append("\n");
        }
        sb.append("Net Take-Home Profit: ").append(formatPeso(summary.getNetProfit()))
                .append(" (").append(pct).append("% of ").append(formatPeso(dailyGoal)).append(" goal)");
        return sb.toString();
    }
}
