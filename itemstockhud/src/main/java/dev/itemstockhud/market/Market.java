package dev.itemstockhud.market;

import java.util.*;

/** Session state of the market. No Minecraft imports, so it can be tested alone. */
public final class Market {
    public static final double BASE_PRICE = 1.0;
    public static final int HISTORY = 50;

    public record Tick(double price, double volume, boolean up) {}

    public record Event(String text, boolean up) {}

    public static final class Position {
        public final String player;
        public final boolean up;
        public double amount;
        /** Sum of amount / entry, which gives an exact weighted entry over several payments. */
        private double units;
        public double lockedPnl;
        public long closedAt; // 0 while open

        Position(String player, boolean up) {
            this.player = player;
            this.up = up;
        }

        public double entry() {
            return amount / units;
        }

        public double pnl(double price) {
            if (closedAt != 0) return lockedPnl;
            double change = amount * ((price - entry()) / entry());
            return up ? change : -change;
        }
    }

    private double price = BASE_PRICE;
    private double totalVolume, upVolume, downVolume;
    private final Deque<Tick> history = new ArrayDeque<>();
    private final LinkedHashMap<String, Position> open = new LinkedHashMap<>();
    private final Deque<Position> closed = new ArrayDeque<>();
    private final Deque<Event> events = new ArrayDeque<>();

    public Market() {
        reset();
    }

    public void reset() {
        price = BASE_PRICE;
        totalVolume = upVolume = downVolume = 0;
        history.clear();
        open.clear();
        closed.clear();
        events.clear();
        history.add(new Tick(BASE_PRICE, 0, true));
    }

    /** Fractional move. Logarithmic in trade size relative to market depth. */
    public double impact(double amount, double sensitivity) {
        double depth = 1_000 + marketCap() + 0.25 * totalVolume;
        double maturity = 1 + 0.15 * Math.log10(1 + totalVolume / 1e6);
        return Math.min(1.5, sensitivity * 0.25 * Math.log1p(amount / depth) / maturity);
    }

    public Position trade(String player, double amount, boolean up, double sensitivity, long now) {
        double move = impact(amount, sensitivity);
        price = up ? price * (1 + move) : price / (1 + move);
        price = Math.max(1e-6, Math.min(1e12, price));
        totalVolume += amount;
        if (up) upVolume += amount;
        else downVolume += amount;

        String key = player.toLowerCase(Locale.ROOT);
        Position p = open.get(key);
        if (p != null && p.up != up) { // switching sides locks in the old position first
            close(player, now);
            p = null;
        }
        if (p == null) {
            p = new Position(player, up);
            open.put(key, p);
        }
        // Entry is the price after the trade, so nobody profits from their own impact at once.
        p.amount += amount;
        p.units += amount / price;

        history.add(new Tick(price, amount, up));
        while (history.size() > HISTORY) history.removeFirst();
        log(player + (up ? " ▲ UP " : " ▼ DOWN ") + Money.compact(amount), up);
        return p;
    }

    public Optional<Position> close(String player, long now) {
        Position p = open.remove(player.toLowerCase(Locale.ROOT));
        if (p == null) return Optional.empty();
        p.lockedPnl = p.pnl(price);
        p.closedAt = now;
        closed.addFirst(p);
        while (closed.size() > 30) closed.removeLast();
        log(p.player + " SOLD " + Money.signed(p.lockedPnl), p.lockedPnl >= 0);
        return Optional.of(p);
    }

    private void log(String text, boolean up) {
        events.addFirst(new Event(text, up));
        while (events.size() > 12) events.removeLast();
    }

    /** Current value of all open positions. */
    public double marketCap() {
        double cap = 0;
        for (Position p : open.values()) cap += Math.max(0, p.amount + p.pnl(price));
        return cap;
    }

    public double price() { return price; }
    public double totalVolume() { return totalVolume; }
    public double upVolume() { return upVolume; }
    public double downVolume() { return downVolume; }
    public List<Tick> history() { return List.copyOf(history); }
    public List<Position> open() { return List.copyOf(open.values()); }
    public List<Position> closed() { return List.copyOf(closed); }
    public List<Event> events() { return List.copyOf(events); }
}
