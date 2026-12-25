package dev.itemstockhud.market;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses server chat lines. Patterns are anchored so normal player chat cannot fake a payment. */
public final class PayParser {
    public record Payment(String player, double amount, boolean up) {}

    public record CloseRequest(String player) {}

    private static final String NAME = "(?<name>\\.?[A-Za-z0-9_]{2,16})";
    private static final String AMOUNT = "\\$?\\s?(?<num>\\d[\\d,]*(?:\\.\\d+)?)\\s?(?<unit>[kKmMbBtT])?(?![A-Za-z0-9_])";
    /** Optional server tags such as [Pay] or [VIP]. Deliberately excludes spaces and arrows (whispers). */
    private static final String TAGS = "^(?:\\[[A-Za-z0-9_+*$]{1,16}\\]\\s*)*";

    private static final Pattern PAID_YOU = Pattern.compile(TAGS + NAME + " (?:has )?(?:paid|sent) you " + AMOUNT + "[.!]?$");
    private static final Pattern RECEIVED = Pattern.compile(TAGS + "(?:You(?: have)? )?[Rr]eceived " + AMOUNT + " from " + NAME + "[.!]?$");
    /** The prefix may not contain ':' or '»', so "Eve: Bob: sell" cannot close Bob. */
    private static final Pattern CLOSE = Pattern.compile(
            "^(?:[^:»>]*?[\\s\\]<|])?" + NAME + ">?\\s*[:»>]\\s*(?i:sell|close)[\\s!.]*$");

    private PayParser() {}

    public static String strip(String raw) {
        return raw.replaceAll("§.", "").trim();
    }

    public static Optional<Payment> payment(String raw) {
        String line = strip(raw);
        Matcher m = PAID_YOU.matcher(line);
        if (!m.matches()) {
            m = RECEIVED.matcher(line);
            if (!m.matches()) return Optional.empty();
        }
        String num = m.group("num");
        double value = Double.parseDouble(num.replace(",", ""));
        String unit = m.group("unit");
        if (unit != null) {
            value *= switch (unit.toLowerCase(Locale.ROOT)) {
                case "k" -> 1e3;
                case "m" -> 1e6;
                case "b" -> 1e9;
                default -> 1e12;
            };
        }
        if (!(value > 0) || value > 1e15) return Optional.empty();
        return Optional.of(new Payment(m.group("name"), value, !num.contains(".")));
    }

    public static Optional<CloseRequest> close(String raw) {
        Matcher m = CLOSE.matcher(strip(raw));
        return m.matches() ? Optional.of(new CloseRequest(m.group("name"))) : Optional.empty();
    }
}
