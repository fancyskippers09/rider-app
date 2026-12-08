package com.fancyskippers.riderapp.ocr;

import android.graphics.Rect;

import com.fancyskippers.riderapp.model.RideEntry;
import com.google.mlkit.vision.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses on-device ML Kit OCR output from Angkas / MC-taxi completed ride screenshots
 * into structured fare, commission, payment method, booking ID, and route fields.
 */
public final class AngkasScreenshotParser {

    public static final class ParsedRide {
        public final String bookingId;
        public final double grossFare;
        public final double netEarnings;
        public final double commissionRate;
        public final String paymentMethod;
        public final String pickupTitle;
        public final String pickupAddress;
        public final String dropoffTitle;
        public final String dropoffAddress;
        public final String rawText;

        public ParsedRide(
                String bookingId,
                double grossFare,
                double netEarnings,
                double commissionRate,
                String paymentMethod,
                String pickupTitle,
                String pickupAddress,
                String dropoffTitle,
                String dropoffAddress,
                String rawText
        ) {
            this.bookingId = bookingId;
            this.grossFare = grossFare;
            this.netEarnings = netEarnings;
            this.commissionRate = commissionRate;
            this.paymentMethod = paymentMethod;
            this.pickupTitle = pickupTitle;
            this.pickupAddress = pickupAddress;
            this.dropoffTitle = dropoffTitle;
            this.dropoffAddress = dropoffAddress;
            this.rawText = rawText;
        }

        public boolean hasCoreAmounts() {
            return grossFare > 0.0 || netEarnings > 0.0;
        }

        public String buildSuggestedNote() {
            StringBuilder sb = new StringBuilder();
            if (!pickupTitle.isEmpty() && !dropoffTitle.isEmpty()) {
                sb.append(pickupTitle).append(" -> ").append(dropoffTitle);
            } else if (!pickupTitle.isEmpty()) {
                sb.append(pickupTitle);
            } else if (!dropoffTitle.isEmpty()) {
                sb.append(dropoffTitle);
            }
            if (!bookingId.isEmpty()) {
                if (sb.length() > 0) {
                    sb.append(" | ");
                }
                sb.append("ID ").append(bookingId);
            }
            return sb.toString();
        }

        public String buildPickupGeocodeQuery() {
            if (!pickupAddress.isEmpty() && !pickupTitle.isEmpty()) {
                return pickupTitle + ", " + pickupAddress;
            }
            return !pickupAddress.isEmpty() ? pickupAddress : pickupTitle;
        }
    }

    private static final Pattern AMOUNT_PATTERN =
            Pattern.compile("(?:[₱PF£RB]|PHP|Php)?\\s*([0-9]{1,5}(?:,[0-9]{3})*\\.\\d{2})(?!\\d)");
    private static final Pattern BOOKING_ID_PATTERN =
            Pattern.compile("(?i)BOOKING\\s*ID\\s*[:#-]?\\s*([A-Za-z0-9_-]{8,})");
    private static final Pattern PERCENT_PATTERN =
            Pattern.compile("(\\d{1,2}(?:\\.\\d{1,2})?)\\s*%");

    private AngkasScreenshotParser() {
    }

    public static ParsedRide parse(Text visionText, double defaultCommissionRate) {
        if (visionText == null) {
            return new ParsedRide("", 0.0, 0.0, defaultCommissionRate, RideEntry.PAYMENT_CASH,
                    "", "", "", "", "");
        }
        List<String> rows = buildVisualRows(visionText);
        StringBuilder rawBuilder = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            if (i > 0) {
                rawBuilder.append('\n');
            }
            rawBuilder.append(rows.get(i));
        }
        String raw = rawBuilder.toString().trim();
        if (raw.isEmpty()) {
            raw = visionText.getText() == null ? "" : visionText.getText().trim();
        }
        return parseRows(rows, raw, defaultCommissionRate);
    }

    public static ParsedRide parseRawText(String rawText, double defaultCommissionRate) {
        String safeRaw = rawText == null ? "" : rawText;
        String[] split = safeRaw.split("\\r?\\n");
        List<String> rows = new ArrayList<>();
        for (String line : split) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                rows.add(trimmed);
            }
        }
        return parseRows(rows, safeRaw, defaultCommissionRate);
    }

    private static ParsedRide parseRows(
            List<String> rows,
            String rawText,
            double defaultCommissionRate
    ) {
        String bookingId = "";
        Matcher bookingMatcher = BOOKING_ID_PATTERN.matcher(rawText);
        if (bookingMatcher.find()) {
            bookingId = bookingMatcher.group(1).trim();
        }

        double totalEarnings = 0.0;
        double totalPayment = 0.0;
        double fareEarnings = 0.0;
        double cashHandling = 0.0;
        double detectedPercent = -1.0;
        String paymentMethod = RideEntry.PAYMENT_CASH;
        boolean foundPaymentMethod = false;
        int paymentMethodRowIdx = -1;

        for (int i = 0; i < rows.size(); i++) {
            String row = rows.get(i);
            String lower = row.toLowerCase(Locale.US);

            if (bookingId.isEmpty()) {
                Matcher m = BOOKING_ID_PATTERN.matcher(row);
                if (m.find()) {
                    bookingId = m.group(1).trim();
                }
            }

            if (lower.contains("total earnings")) {
                double val = extractAmount(row);
                if (val <= 0.0 && i + 1 < rows.size()) {
                    val = extractAmount(rows.get(i + 1));
                }
                if (val > 0.0 && totalEarnings <= 0.0) {
                    totalEarnings = val;
                }
            }

            if (lower.contains("total payment")) {
                double val = extractAmount(row);
                if (val <= 0.0 && i + 1 < rows.size()) {
                    val = extractAmount(rows.get(i + 1));
                }
                if (val > 0.0) {
                    totalPayment = val;
                }
            }

            if (lower.contains("collected payment")) {
                double val = extractAmount(row);
                if (val <= 0.0 && i - 1 >= 0) {
                    val = extractAmount(rows.get(i - 1));
                }
                if (val > 0.0 && totalPayment <= 0.0) {
                    totalPayment = val;
                }
            }

            if (lower.contains("fare earnings")) {
                double val = extractAmount(row);
                if (val > 0.0) {
                    fareEarnings = val;
                }
                Matcher pm = PERCENT_PATTERN.matcher(row);
                if (pm.find()) {
                    try {
                        detectedPercent = Double.parseDouble(pm.group(1));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }

            if (lower.contains("cash handling")) {
                double val = extractAmount(row);
                if (val > 0.0) {
                    cashHandling = val;
                }
            }

            if (lower.contains("payment method")) {
                paymentMethodRowIdx = i;
                String candidate = lower;
                if (i + 1 < rows.size() && !containsCashOrWallet(lowerAfterKeyword(lower, "payment method"))) {
                    candidate = candidate + " " + rows.get(i + 1).toLowerCase(Locale.US);
                }
                if (candidate.contains("cashless")
                        || candidate.contains("gcash")
                        || candidate.contains("maya")
                        || candidate.contains("paymaya")
                        || candidate.contains("grabpay")
                        || candidate.contains("card")
                        || candidate.contains("wallet")
                        || candidate.contains("online")
                        || candidate.contains("qr")) {
                    paymentMethod = RideEntry.PAYMENT_CASHLESS;
                    foundPaymentMethod = true;
                } else if (candidate.contains("cash")) {
                    paymentMethod = RideEntry.PAYMENT_CASH;
                    foundPaymentMethod = true;
                }
            }
        }

        if (totalEarnings <= 0.0 && fareEarnings > 0.0) {
            totalEarnings = fareEarnings + cashHandling;
        }

        if (!foundPaymentMethod) {
            String lowerRaw = rawText.toLowerCase(Locale.US);
            if (lowerRaw.contains("cashless") || lowerRaw.contains("gcash") || lowerRaw.contains("maya")) {
                paymentMethod = RideEntry.PAYMENT_CASHLESS;
            }
        }

        // Fall back to ordered monetary amounts if labels got partially garbled
        if (totalPayment <= 0.0 && totalEarnings > 0.0) {
            double commission = detectedPercent > 0.0 ? detectedPercent : defaultCommissionRate;
            if (commission < 95.0) {
                totalPayment = roundCents(totalEarnings / (1.0 - (commission / 100.0)));
            }
        } else if (totalEarnings <= 0.0 && totalPayment > 0.0) {
            double commission = detectedPercent > 0.0 ? detectedPercent : defaultCommissionRate;
            totalEarnings = roundCents(totalPayment * (1.0 - (commission / 100.0)));
        }

        double effectiveCommissionRate;
        if (totalPayment > 0.0 && totalEarnings > 0.0 && totalEarnings <= totalPayment) {
            effectiveCommissionRate = ((totalPayment - totalEarnings) / totalPayment) * 100.0;
        } else if (detectedPercent >= 0.0 && detectedPercent <= 100.0) {
            effectiveCommissionRate = detectedPercent;
        } else {
            effectiveCommissionRate = defaultCommissionRate;
        }

        // Extract pickup and dropoff rows appearing after Payment Method (or after Total Payment)
        int startIdx = paymentMethodRowIdx >= 0 ? paymentMethodRowIdx + 1 : findLastAmountRowIndex(rows) + 1;
        String[] addresses = extractAddresses(rows, startIdx);

        return new ParsedRide(
                bookingId,
                roundCents(totalPayment),
                roundCents(totalEarnings),
                effectiveCommissionRate,
                paymentMethod,
                addresses[0],
                addresses[1],
                addresses[2],
                addresses[3],
                rawText
        );
    }

    private static List<String> buildVisualRows(Text visionText) {
        List<Text.Line> lines = new ArrayList<>();
        for (Text.TextBlock block : visionText.getTextBlocks()) {
            lines.addAll(block.getLines());
        }
        if (lines.isEmpty()) {
            return Collections.emptyList();
        }
        Collections.sort(lines, new Comparator<Text.Line>() {
            @Override
            public int compare(Text.Line a, Text.Line b) {
                Rect ra = a.getBoundingBox();
                Rect rb = b.getBoundingBox();
                int ya = ra == null ? 0 : ra.top;
                int yb = rb == null ? 0 : rb.top;
                if (ya != yb) {
                    return Integer.compare(ya, yb);
                }
                int xa = ra == null ? 0 : ra.left;
                int xb = rb == null ? 0 : rb.left;
                return Integer.compare(xa, xb);
            }
        });

        List<List<Text.Line>> grouped = new ArrayList<>();
        List<Integer> rowCenterYs = new ArrayList<>();
        List<Integer> rowHeights = new ArrayList<>();

        for (Text.Line line : lines) {
            Rect box = line.getBoundingBox();
            int centerY = box == null ? 0 : box.centerY();
            int height = box == null ? 24 : Math.max(16, box.height());

            int matchIdx = -1;
            for (int i = grouped.size() - 1; i >= 0; i--) {
                int tol = Math.max(18, (int) (Math.max(height, rowHeights.get(i)) * 0.65));
                if (Math.abs(centerY - rowCenterYs.get(i)) <= tol) {
                    matchIdx = i;
                    break;
                }
            }
            if (matchIdx >= 0) {
                grouped.get(matchIdx).add(line);
            } else {
                List<Text.Line> newGroup = new ArrayList<>();
                newGroup.add(line);
                grouped.add(newGroup);
                rowCenterYs.add(centerY);
                rowHeights.add(height);
            }
        }

        List<String> rows = new ArrayList<>();
        for (List<Text.Line> rowLines : grouped) {
            Collections.sort(rowLines, new Comparator<Text.Line>() {
                @Override
                public int compare(Text.Line a, Text.Line b) {
                    Rect ra = a.getBoundingBox();
                    Rect rb = b.getBoundingBox();
                    return Integer.compare(ra == null ? 0 : ra.left, rb == null ? 0 : rb.left);
                }
            });
            StringBuilder sb = new StringBuilder();
            for (Text.Line line : rowLines) {
                String t = line.getText().trim();
                if (!t.isEmpty()) {
                    if (sb.length() > 0) {
                        sb.append(' ');
                    }
                    sb.append(t);
                }
            }
            String rowText = sb.toString().trim();
            if (!rowText.isEmpty()) {
                rows.add(rowText);
            }
        }
        return rows;
    }

    private static int findLastAmountRowIndex(List<String> rows) {
        int last = -1;
        for (int i = 0; i < rows.size(); i++) {
            String lower = rows.get(i).toLowerCase(Locale.US);
            if (lower.contains("total payment") || lower.contains("payment method")) {
                last = i;
            }
        }
        return last;
    }

    private static String[] extractAddresses(List<String> rows, int startIdx) {
        List<String> tail = new ArrayList<>();
        for (int i = Math.max(0, startIdx); i < rows.size(); i++) {
            String t = rows.get(i).trim();
            if (t.length() < 3) {
                continue;
            }
            String lower = t.toLowerCase(Locale.US);
            if (lower.equals("cash") || lower.equals("cashless") || lower.startsWith("payment method")) {
                continue;
            }
            tail.add(t);
        }
        if (tail.isEmpty()) {
            return new String[]{"", "", "", ""};
        }

        // Split tail into Pickup chunk and Dropoff chunk where the full Philippine address ends
        int splitIdx = -1;
        for (int i = 0; i < tail.size() - 1; i++) {
            String lower = tail.get(i).toLowerCase(Locale.US);
            if (lower.contains("philippines") || lower.contains("metro manila")) {
                splitIdx = i + 1;
                break;
            }
        }
        if (splitIdx <= 0 && tail.size() >= 3) {
            splitIdx = tail.size() / 2;
        }

        List<String> pickupLines = splitIdx > 0 ? tail.subList(0, splitIdx) : tail;
        List<String> dropoffLines = splitIdx > 0 ? tail.subList(splitIdx, tail.size()) : Collections.emptyList();

        String[] pickup = splitTitleAndAddress(pickupLines);
        String[] dropoff = splitTitleAndAddress(dropoffLines);
        return new String[]{pickup[0], pickup[1], dropoff[0], dropoff[1]};
    }

    private static String[] splitTitleAndAddress(List<String> lines) {
        if (lines == null || lines.isEmpty()) {
            return new String[]{"", ""};
        }
        StringBuilder title = new StringBuilder();
        StringBuilder address = new StringBuilder();
        boolean inAddress = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String lower = line.toLowerCase(Locale.US);
            if (i > 0 && (inAddress
                    || lower.contains("philippines")
                    || lower.contains("metro manila")
                    || lower.contains("city")
                    || line.contains(","))) {
                inAddress = true;
            }
            if (inAddress) {
                if (address.length() > 0) {
                    address.append(' ');
                }
                address.append(line);
            } else {
                if (title.length() > 0) {
                    title.append(' ');
                }
                title.append(line);
            }
        }
        return new String[]{title.toString().trim(), address.toString().trim()};
    }

    private static String lowerAfterKeyword(String lower, String keyword) {
        int idx = lower.indexOf(keyword);
        return idx >= 0 ? lower.substring(idx + keyword.length()) : lower;
    }

    private static boolean containsCashOrWallet(String text) {
        return text.contains("cash")
                || text.contains("gcash")
                || text.contains("maya")
                || text.contains("card")
                || text.contains("wallet");
    }

    private static double extractAmount(String text) {
        if (text == null || text.isEmpty()) {
            return 0.0;
        }
        Matcher m = AMOUNT_PATTERN.matcher(text);
        double found = 0.0;
        while (m.find()) {
            String raw = m.group(1).replace(",", "");
            try {
                double val = Double.parseDouble(raw);
                if (val > 0.0) {
                    found = val;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return found;
    }

    private static double roundCents(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
