package com.fancyskippers.riderapp.bot;

import android.location.Location;
import androidx.annotation.Nullable;
import com.fancyskippers.riderapp.data.HotspotDataProvider;
import com.fancyskippers.riderapp.data.HotspotDataProvider.TimeWindow;
import com.fancyskippers.riderapp.data.RiderRepository;
import com.fancyskippers.riderapp.model.DailySummary;
import com.fancyskippers.riderapp.model.ExpenseEntry;
import com.fancyskippers.riderapp.model.HotspotZone;
import com.fancyskippers.riderapp.model.RideEntry;
import com.fancyskippers.riderapp.util.CurrencyFormatter;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * On-device Riders Helper Assistant Bot (with optional user-supplied Gemini API key support).
 */
public final class RiderBotEngine {

    public static class BotReply {
        public final String message;
        public final boolean dataChanged;
        @Nullable
        public final HotspotZone suggestedZone;

        public BotReply(String message, boolean dataChanged, @Nullable HotspotZone suggestedZone) {
            this.message = message;
            this.dataChanged = dataChanged;
            this.suggestedZone = suggestedZone;
        }
    }

    private static final Pattern NUMBER_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)");

    private RiderBotEngine() {
    }

    public static BotReply processQuery(
            String rawQuery,
            RiderRepository repository,
            @Nullable Location currentLocation
    ) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        String lower = query.toLowerCase(Locale.US);

        if (lower.isEmpty()) {
            return new BotReply("Ask me about your earnings, where to ride next, or type \"log ride 150\"!", false, null);
        }

        // 1. Command: Log a ride (e.g. "log ride 150", "add ride 120 tip 20 cashless")
        if ((lower.contains("log") || lower.contains("add")) && lower.contains("ride")) {
            return handleLogRideCommand(lower, repository);
        }

        // 2. Command: Log fuel / expense (e.g. "log fuel 100", "expense food 85")
        if ((lower.contains("log") || lower.contains("add") || lower.contains("expense"))
                && (lower.contains("fuel") || lower.contains("gas") || lower.contains("food")
                || lower.contains("load") || lower.contains("expense"))) {
            return handleLogExpenseCommand(lower, repository);
        }

        // 3. Command: Undo last action
        if (lower.equals("undo") || lower.contains("undo last")) {
            String removed = repository.undoLastAction();
            if (removed == null) {
                return new BotReply("Nothing left to undo.", false, null);
            }
            return new BotReply("Undid " + removed + ". Your totals are updated.", true, null);
        }

        // 4. Question: Where to ride / hotspot recommendation
        if (lower.contains("where") || lower.contains("hotspot") || lower.contains("book")
                || lower.contains("place") || lower.contains("area") || lower.contains("rush")) {
            return buildHotspotAdvice(repository, currentLocation);
        }

        // 5. Question: Daily goal / how many rides left
        if (lower.contains("goal") || lower.contains("target") || lower.contains("how many")
                || lower.contains("remaining") || lower.contains("needed")) {
            return buildGoalAdvice(repository);
        }

        // 6. Question: History / best day / weekly stats
        if (lower.contains("history") || lower.contains("best") || lower.contains("week")
                || lower.contains("all time") || lower.contains("total")) {
            return buildHistoryAdvice(repository);
        }

        // 7. Question: Today's earnings / wallet / shift / cash
        if (lower.contains("earn") || lower.contains("today") || lower.contains("profit")
                || lower.contains("wallet") || lower.contains("cash") || lower.contains("summary")
                || lower.contains("shift")) {
            return buildEarningsAdvice(repository);
        }

        // 8. Help
        if (lower.contains("help") || lower.contains("command")) {
            return new BotReply(
                    "I can help you right on your phone (offline):\n"
                            + "• \"How are my earnings today?\"\n"
                            + "• \"Where should I go now?\"\n"
                            + "• \"How many rides to hit my goal?\"\n"
                            + "• \"Show my best day & history\"\n"
                            + "• \"Log ride 150\" or \"Log cashless ride 120 tip 20\"\n"
                            + "• \"Log fuel 100\" or \"Expense food 80\"\n"
                            + "• \"Undo\"",
                    false,
                    null
            );
        }

        // 9. Optional BYO Gemini API key if the user configured one in Feature Options
        String apiKey = repository.getAiApiKey();
        if (!apiKey.isEmpty()) {
            String cloud = queryGeminiWithRiderContext(apiKey, query, repository);
            if (cloud != null && !cloud.isEmpty()) {
                return new BotReply(cloud, false, null);
            }
        }

        // Smart fallback combining today's snapshot + nearest hotspot
        return new BotReply(
                buildEarningsAdvice(repository).message
                        + "\n\nTip: Type \"where\" for top hotspots, \"goal\" for target math, or \"log ride 150\" to log a trip.",
                false,
                null
        );
    }

    private static BotReply handleLogRideCommand(String lower, RiderRepository repository) {
        double gross = extractFirstNumber(lower);
        if (gross <= 0) {
            return new BotReply("Tell me the fare amount, e.g. \"log ride 150\".", false, null);
        }
        double tip = 0.0;
        Matcher tipMatcher = Pattern.compile("tip\\s+(\\d+(?:\\.\\d+)?)").matcher(lower);
        if (tipMatcher.find()) {
            tip = Double.parseDouble(tipMatcher.group(1));
        }
        String method = lower.contains("cashless") || lower.contains("gcash") || lower.contains("wallet")
                ? RideEntry.PAYMENT_CASHLESS
                : RideEntry.PAYMENT_CASH;
        double rate = repository.getCommissionRate();

        RideEntry entry = new RideEntry(
                UUID.randomUUID().toString(),
                CurrencyFormatter.todayDateKey(),
                System.currentTimeMillis(),
                gross,
                tip,
                rate,
                method,
                "Logged via Riders Bot"
        );
        repository.addRide(entry);
        DailySummary summary = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        return new BotReply(
                String.format(Locale.US,
                        "Logged %s (%s)%s.\nNet for this ride: %s\nToday's Net Profit is now %s (%d trips).",
                        CurrencyFormatter.formatPeso(gross),
                        method,
                        tip > 0 ? " + " + CurrencyFormatter.formatPeso(tip) + " tip" : "",
                        CurrencyFormatter.formatPeso(entry.getNetEarnings()),
                        CurrencyFormatter.formatPeso(summary.getNetProfit()),
                        summary.getRideCount()),
                true,
                null
        );
    }

    private static BotReply handleLogExpenseCommand(String lower, RiderRepository repository) {
        double amount = extractFirstNumber(lower);
        if (amount <= 0) {
            return new BotReply("Tell me the expense amount, e.g. \"log fuel 100\".", false, null);
        }
        String category = "Other";
        if (lower.contains("fuel") || lower.contains("gas")) {
            category = "Fuel";
        } else if (lower.contains("food") || lower.contains("lunch") || lower.contains("water")) {
            category = "Food";
        } else if (lower.contains("load") || lower.contains("data")) {
            category = "Load/Data";
        } else if (lower.contains("maint") || lower.contains("oil")) {
            category = "Maintenance";
        }

        ExpenseEntry entry = new ExpenseEntry(
                UUID.randomUUID().toString(),
                CurrencyFormatter.todayDateKey(),
                System.currentTimeMillis(),
                category,
                amount,
                "Logged via Riders Bot"
        );
        repository.addExpense(entry);
        DailySummary summary = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        return new BotReply(
                "Logged -" + CurrencyFormatter.formatPeso(amount) + " (" + category + ").\n"
                        + "Today's Net Profit is now " + CurrencyFormatter.formatPeso(summary.getNetProfit()) + ".",
                true,
                null
        );
    }

    private static BotReply buildEarningsAdvice(RiderRepository repository) {
        DailySummary s = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        double goal = repository.getDailyGoal();
        int pct = goal > 0 ? (int) Math.round((s.getNetProfit() / goal) * 100.0) : 0;

        StringBuilder sb = new StringBuilder();
        sb.append("Today's Snapshot (").append(s.getRideCount()).append(" trips):\n")
                .append("• Net Take-Home: ").append(CurrencyFormatter.formatPeso(s.getNetProfit()))
                .append(" (").append(pct).append("% of ").append(CurrencyFormatter.formatPeso(goal)).append(" goal)\n")
                .append("• Gross: ").append(CurrencyFormatter.formatPeso(s.getTotalGross()))
                .append(" | Comm: -").append(CurrencyFormatter.formatPeso(s.getTotalCommission())).append("\n")
                .append("• Tips: +").append(CurrencyFormatter.formatPeso(s.getTotalTips()))
                .append(" | Expenses: -").append(CurrencyFormatter.formatPeso(s.getTotalExpenses())).append("\n")
                .append("• Cash in Pocket: ").append(CurrencyFormatter.formatPeso(s.getCashInPocket()));

        if (repository.isShiftActive()) {
            long elapsed = repository.getShiftElapsedMs();
            double hrs = Math.max(elapsed / 3_600_000.0, 1.0 / 60.0);
            sb.append("\n• Shift Pace: ").append(CurrencyFormatter.formatDuration(elapsed))
                    .append(" (").append(CurrencyFormatter.formatPeso(s.getNetProfit() / hrs)).append("/hr)");
        }
        if (repository.isWalletEnabled()) {
            double bal = repository.getWalletBalance();
            sb.append("\n• Rider Wallet: ").append(CurrencyFormatter.formatPeso(bal));
            if (bal < repository.getLowWalletThreshold()) {
                sb.append(" (LOW — top up soon!)");
            }
        }
        return new BotReply(sb.toString(), false, null);
    }

    private static BotReply buildGoalAdvice(RiderRepository repository) {
        DailySummary s = repository.calculateSummary(CurrencyFormatter.todayDateKey());
        double goal = repository.getDailyGoal();
        double remaining = goal - s.getNetProfit();
        if (remaining <= 0) {
            return new BotReply(
                    "Congrats! You already hit your " + CurrencyFormatter.formatPeso(goal)
                            + " goal with " + CurrencyFormatter.formatPeso(s.getNetProfit()) + " net profit today.",
                    false,
                    null
            );
        }
        double avgPerRide = s.getAveragePerRide() > 0 ? s.getAveragePerRide() : 85.0;
        int ridesNeeded = (int) Math.ceil(remaining / avgPerRide);
        return new BotReply(
                "You need " + CurrencyFormatter.formatPeso(remaining) + " more to hit your "
                        + CurrencyFormatter.formatPeso(goal) + " daily goal.\n"
                        + "At " + CurrencyFormatter.formatPeso(avgPerRide)
                        + " avg net/ride, that's about " + ridesNeeded + " more rides.",
                false,
                null
        );
    }

    private static BotReply buildHistoryAdvice(RiderRepository repository) {
        List<DailySummary> days = repository.getAllDaySummaries();
        if (days.isEmpty()) {
            return new BotReply("No past days logged yet. Log your first ride to start building stats!", false, null);
        }
        double totalNet = 0.0;
        int totalTrips = 0;
        DailySummary best = days.get(0);
        for (DailySummary d : days) {
            totalNet += d.getNetProfit();
            totalTrips += d.getRideCount();
            if (d.getNetProfit() > best.getNetProfit()) {
                best = d;
            }
        }
        double avgDay = totalNet / days.size();
        return new BotReply(
                "All-Time Stats (" + days.size() + " days, " + totalTrips + " trips):\n"
                        + "• Total Net Profit: " + CurrencyFormatter.formatPeso(totalNet) + "\n"
                        + "• Average per Day: " + CurrencyFormatter.formatPeso(avgDay) + "\n"
                        + "• Best Day: " + CurrencyFormatter.formatDisplayDate(best.getDateKey())
                        + " (" + CurrencyFormatter.formatPeso(best.getNetProfit()) + " across "
                        + best.getRideCount() + " trips)",
                false,
                null
        );
    }

    private static BotReply buildHotspotAdvice(RiderRepository repository, @Nullable Location loc) {
        List<HotspotZone> zones = HotspotDataProvider.getEstimatedHotspots(TimeWindow.NOW);
        zones.addAll(repository.getBookerPins());

        HotspotZone best = null;
        double bestScore = -1.0;
        float bestDistMeters = 0f;

        for (HotspotZone z : zones) {
            if (z.isRoadAlert()) {
                continue;
            }
            double score = z.getEffectiveIntensity();
            float dist = 0f;
            if (loc != null) {
                float[] res = new float[1];
                Location.distanceBetween(loc.getLatitude(), loc.getLongitude(), z.getLatitude(), z.getLongitude(), res);
                dist = res[0];
                // Prefer high-demand spots that are reasonably close.
                score = z.getEffectiveIntensity() * 100.0 - (dist / 1000.0) * 3.5;
            }
            if (best == null || score > bestScore) {
                best = z;
                bestScore = score;
                bestDistMeters = dist;
            }
        }

        if (best == null) {
            return new BotReply("Open the Heatmap tab to view demand areas.", false, null);
        }
        int pct = (int) Math.round(best.getEffectiveIntensity() * 100.0);
        String distText = loc != null
                ? String.format(Locale.US, " (%.1f km away)", bestDistMeters / 1000f)
                : "";
        return new BotReply(
                "Current Window: " + HotspotDataProvider.getWindowDisplayName(TimeWindow.NOW) + "\n"
                        + "Recommended Spot: " + best.getName() + distText + "\n"
                        + "Demand: " + best.getDemandTierLabel() + " (" + pct + "%)\n"
                        + best.getPeakInfo() + "\n\nTap \"View on Heatmap\" below to jump straight there.",
                false,
                best
        );
    }

    private static double extractFirstNumber(String text) {
        Matcher m = NUMBER_PATTERN.matcher(text);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (NumberFormatException ignored) {
            }
        }
        return 0.0;
    }

    @Nullable
    private static String queryGeminiWithRiderContext(
            String apiKey,
            String userPrompt,
            RiderRepository repository
    ) {
        HttpURLConnection conn = null;
        try {
            DailySummary s = repository.calculateSummary(CurrencyFormatter.todayDateKey());
            String context = "You are Riders Bot inside the Riders Helper Android app for a Philippine motorcycle rider. "
                    + "Keep answers concise and practical. Today's stats: trips=" + s.getRideCount()
                    + ", netProfit=₱" + String.format(Locale.US, "%.2f", s.getNetProfit())
                    + ", goal=₱" + String.format(Locale.US, "%.0f", repository.getDailyGoal())
                    + ", cashInPocket=₱" + String.format(Locale.US, "%.2f", s.getCashInPocket()) + ". ";

            URL url = new URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + apiKey);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(8000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            JSONObject part = new JSONObject().put("text", context + "User question: " + userPrompt);
            JSONObject content = new JSONObject().put("parts", new JSONArray().put(part));
            JSONObject body = new JSONObject().put("contents", new JSONArray().put(content));

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }
            if (conn.getResponseCode() == 200) {
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                JSONObject resp = new JSONObject(sb.toString());
                return resp.getJSONArray("candidates")
                        .getJSONObject(0)
                        .getJSONObject("content")
                        .getJSONArray("parts")
                        .getJSONObject(0)
                        .getString("text")
                        .trim();
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
        return null;
    }
}
