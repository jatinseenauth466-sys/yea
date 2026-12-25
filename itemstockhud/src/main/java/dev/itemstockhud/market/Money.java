package dev.itemstockhud.market;

import java.util.Locale;

public final class Money {
    private static final String[] UNITS = {"", "K", "M", "B", "T"};

    private Money() {}

    public static String compact(double v) {
        double a = Math.abs(v);
        int u = 0;
        while (a >= 999.995 && u < UNITS.length - 1) {
            a /= 1000;
            u++;
        }
        String n = String.format(Locale.ROOT, "%.2f", a);
        if (n.contains(".")) n = n.replaceAll("0+$", "").replaceAll("\\.$", "");
        return (v < 0 && !n.equals("0") ? "-" : "") + "$" + n + UNITS[u];
    }

    public static String signed(double v) {
        String s = compact(v);
        return v > 0 && !s.equals("$0") ? "+" + s : s;
    }

    public static String price(double p) {
        if (p >= 1000) return compact(p);
        return String.format(Locale.ROOT, p < 0.01 ? "$%.6f" : "$%.2f", p);
    }
}
