package com.fancyskippers.riderapp.model;

/**
 * Aggregated earnings and expense totals for a single day.
 */
public class DailySummary {
    private final String dateKey;
    private final int rideCount;
    private final double totalGross;
    private final double totalCommission;
    private final double totalTips;
    private final double totalExpenses;
    private final double cashCollected;
    private final double cashlessEarnings;

    public DailySummary(
            String dateKey,
            int rideCount,
            double totalGross,
            double totalCommission,
            double totalTips,
            double totalExpenses,
            double cashCollected,
            double cashlessEarnings
    ) {
        this.dateKey = dateKey;
        this.rideCount = rideCount;
        this.totalGross = totalGross;
        this.totalCommission = totalCommission;
        this.totalTips = totalTips;
        this.totalExpenses = totalExpenses;
        this.cashCollected = cashCollected;
        this.cashlessEarnings = cashlessEarnings;
    }

    public String getDateKey() {
        return dateKey;
    }

    public int getRideCount() {
        return rideCount;
    }

    public double getTotalGross() {
        return totalGross;
    }

    public double getTotalCommission() {
        return totalCommission;
    }

    public double getTotalTips() {
        return totalTips;
    }

    public double getTotalExpenses() {
        return totalExpenses;
    }

    public double getCashCollected() {
        return cashCollected;
    }

    public double getCashlessEarnings() {
        return cashlessEarnings;
    }

    /** Physical cash on hand assuming daily expenses are paid in cash. */
    public double getCashInPocket() {
        return cashCollected - totalExpenses;
    }

    /** Ride earnings after commission and including tips, before expenses. */
    public double getNetRideEarnings() {
        return (totalGross - totalCommission) + totalTips;
    }

    /** Final take-home profit after subtracting daily expenses. */
    public double getNetProfit() {
        return getNetRideEarnings() - totalExpenses;
    }

    /** Average net earnings per ride, or 0 when no rides have been logged. */
    public double getAveragePerRide() {
        return rideCount == 0 ? 0.0 : getNetRideEarnings() / rideCount;
    }
}
