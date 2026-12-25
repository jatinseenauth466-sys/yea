package dev.itemstockhud.ui;

import dev.itemstockhud.ModState;
import dev.itemstockhud.market.Market;
import dev.itemstockhud.market.Money;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static dev.itemstockhud.ui.Draw.*;

public final class HudRenderer {
    public enum Hit { NONE, TOGGLE, SETTINGS }

    private static final int W = 232, H = 310, MARGIN = 4, PILL_W = 66, PILL_H = 14;

    private static float anim;
    private static long lastFrame;
    private static double shownMin = 0.9, shownMax = 1.1;
    // Last drawn panel placement, for mouse hit tests.
    private static float scale = 1;
    private static int panelX;

    private HudRenderer() {}

    public static Hit hit(double mx, double my) {
        int sw = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        if (!ModState.enabled) {
            return inside(mx, my, sw - PILL_W - MARGIN, MARGIN, PILL_W, PILL_H) ? Hit.SETTINGS : Hit.NONE;
        }
        if (!ModState.expanded) {
            return inside(mx, my, sw - PILL_W - MARGIN, MARGIN, PILL_W, PILL_H) ? Hit.TOGGLE : Hit.NONE;
        }
        double lx = (mx - panelX) / scale, ly = (my - MARGIN) / scale;
        if (inside(lx, ly, W - 34, 6, 12, 12)) return Hit.SETTINGS;
        if (inside(lx, ly, W - 18, 6, 12, 12)) return Hit.TOGGLE;
        return Hit.NONE;
    }

    public static void render(GuiGraphicsExtractor c) {
        Minecraft client = Minecraft.getInstance();
        int sw = c.guiWidth(), sh = c.guiHeight();
        double mx = client.mouseHandler.xpos() * sw / client.getWindow().getScreenWidth();
        double my = client.mouseHandler.ypos() * sh / client.getWindow().getScreenHeight();
        boolean cursor = client.gui.screen() != null;

        long now = ModState.now();
        float dt = Math.min(100, now - lastFrame);
        lastFrame = now;
        boolean open = ModState.enabled && ModState.expanded;
        anim = Math.max(0, Math.min(1, anim + (open ? dt : -dt) / 220f));

        if (anim <= 0) {
            int x = sw - PILL_W - MARGIN;
            panel(c, x, MARGIN, PILL_W, PILL_H, PANEL, BORDER);
            if (cursor && inside(mx, my, x, MARGIN, PILL_W, PILL_H)) c.fill(x + 1, MARGIN + 1, x + PILL_W - 1, MARGIN + PILL_H - 1, HOVER);
            String label = ModState.enabled ? "[ STOCKS ]" : "[ OFF ]";
            text(c, label, x + (PILL_W - font().width(label)) / 2, MARGIN + 3, ModState.enabled ? CYAN : MUTED);
        } else {
            float ease = 1 - (1 - anim) * (1 - anim) * (1 - anim);
            scale = Math.min(1f, (sh - 2f * MARGIN) / H);
            panelX = Math.round(sw - (W * scale + MARGIN) * ease);
            c.pose().pushMatrix();
            c.pose().translate(panelX, MARGIN);
            c.pose().scale(scale, scale);
            double lx = cursor ? (mx - panelX) / scale : -1, ly = cursor ? (my - MARGIN) / scale : -1;
            drawPanel(c, lx, ly, now, dt);
            c.pose().popMatrix();
        }
        drawToast(c, sw, now, open);
    }

    private static void drawPanel(GuiGraphicsExtractor c, double mx, double my, long now, float dt) {
        Market m = ModState.MARKET;
        long pulse = now - ModState.toastAt;
        int border = pulse < 600 && (pulse / 150) % 2 == 0 ? (ModState.toastUp ? UP : DOWN) : BORDER;
        panel(c, 0, 0, W, H, PANEL, border);

        // Header
        if (!ModState.item.isEmpty()) c.item(ModState.item, 5, 4);
        else panel(c, 5, 4, 16, 16, 0x33000000, BORDER);
        text(c, fit(ModState.itemName, W - 66), 26, 4, TEXT);
        text(c, fit(ModState.itemId.isEmpty() ? "/stock set" : ModState.itemId, W - 66), 26, 14, MUTED);
        button(c, W - 34, 6, mx, my);
        gear(c, W - 32, 8);
        button(c, W - 18, 6, mx, my);
        text(c, "x", W - 14, 8, MUTED);
        divider(c, 24);

        // Stats
        List<Market.Tick> history = m.history();
        double change = (m.price() / Market.BASE_PRICE - 1) * 100;
        text(c, Money.price(m.price()), 6, 29, TEXT);
        right(c, String.format(Locale.ROOT, "%+.2f%%", change), W - 6, 29, change >= 0 ? UP : DOWN);
        text(c, "Cap " + Money.compact(m.marketCap()), 6, 41, MUTED);
        right(c, "Vol " + Money.compact(m.totalVolume()), W - 6, 41, MUTED);
        text(c, "▲ " + Money.compact(m.upVolume()), 6, 52, UP);
        right(c, "▼ " + Money.compact(m.downVolume()), W - 6, 52, DOWN);
        double total = m.upVolume() + m.downVolume();
        int split = total == 0 ? W / 2 : 6 + (int) ((W - 12) * m.upVolume() / total);
        c.fill(6, 62, split, 64, total == 0 ? BORDER : UP);
        c.fill(split, 62, W - 6, 64, total == 0 ? BORDER : DOWN);

        chart(c, history, 6, 69, W - 12, 72, dt);
        divider(c, 169);

        // Traders: open positions, plus just-closed ones while they flash
        List<Market.Position> cards = new ArrayList<>(m.closed().stream().filter(p -> now - p.closedAt < 900).toList());
        List<Market.Position> open = new ArrayList<>(m.open());
        for (int i = open.size() - 1; i >= 0; i--) cards.add(open.get(i)); // newest first
        text(c, "Traders (" + open.size() + ")", 6, 173, MUTED);
        if (cards.size() > 6) right(c, "+" + (cards.size() - 6) + " more", W - 6, 173, MUTED);
        if (cards.isEmpty()) text(c, "Waiting for a /pay", 6, 188, MUTED);
        for (int i = 0; i < Math.min(6, cards.size()); i++) {
            card(c, cards.get(i), 6 + (i % 2) * 111, 184 + (i / 2) * 26, mx, my, now);
        }
        divider(c, 263);

        // Closed list
        List<Market.Position> closed = m.closed().stream().filter(p -> now - p.closedAt >= 900).limit(3).toList();
        text(c, "Closed", 6, 267, MUTED);
        for (int i = 0; i < closed.size(); i++) {
            Market.Position p = closed.get(i);
            text(c, fit(p.player, 100), 50, 267 + i * 9, TEXT);
            right(c, Money.signed(p.lockedPnl), W - 6, 267 + i * 9, p.lockedPnl >= 0 ? UP : DOWN);
        }
        divider(c, 295);
        ticker(c, m.events(), 6, 299, W - 12, now);
    }

    private static void chart(GuiGraphicsExtractor c, List<Market.Tick> h, int x, int y, int w, int height, float dt) {
        double min = h.stream().mapToDouble(Market.Tick::price).min().orElse(1);
        double max = h.stream().mapToDouble(Market.Tick::price).max().orElse(1);
        double pad = Math.max((max - min) * 0.1, max * 0.02);
        double ease = 1 - Math.exp(-dt / 120.0);
        shownMin += (min - pad - shownMin) * ease;
        shownMax += (max + pad - shownMax) * ease;
        double range = Math.max(1e-9, shownMax - shownMin);

        for (int gy = 0; gy <= 3; gy++) {
            int lineY = y + gy * (height - 1) / 3;
            for (int gx = x; gx < x + w; gx += 6) c.fill(gx, lineY, Math.min(gx + 3, x + w), lineY + 1, 0x66505870);
        }
        double maxVol = h.stream().mapToDouble(Market.Tick::volume).max().orElse(0);
        int volTop = y + height + 3, volH = 22;
        float step = (float) w / Market.HISTORY;
        int lastY = 0;
        for (int i = 0; i < h.size(); i++) {
            Market.Tick t = h.get(i);
            int x1 = x + Math.round(i * step), x2 = x + Math.round((i + 1) * step);
            double norm = Math.max(0, Math.min(1, (t.price() - shownMin) / range));
            int py = y + height - 1 - (int) Math.round(norm * (height - 1));
            int color = t.up() ? UP : DOWN;
            if (i > 0) c.fill(x1, Math.min(lastY, py), x1 + 1, Math.max(lastY, py) + 1, color);
            c.fill(x1, py, x2, py + 1, color);
            lastY = py;
            if (t.volume() > 0) { // log scale keeps small trades visible
                int bar = Math.max(1, (int) Math.round(volH * Math.log1p(t.volume()) / Math.log1p(maxVol)));
                c.fill(x1, volTop + volH - bar, Math.max(x1 + 1, x2 - 1), volTop + volH, alpha(color, 0x99));
            }
        }
        text(c, Money.price(Math.max(0, shownMax)), x + 1, y + 2, MUTED);
        text(c, Money.price(Math.max(0, shownMin)), x + 1, y + height - 10, MUTED);
    }

    private static void card(GuiGraphicsExtractor c, Market.Position p, int x, int y, double mx, double my, long now) {
        double pnl = p.pnl(ModState.MARKET.price());
        boolean flash = p.closedAt != 0 && ((now - p.closedAt) / 150) % 2 == 0;
        panel(c, x, y, 109, 24, flash ? alpha(pnl >= 0 ? UP : DOWN, 0x66) : 0x66000000,
                inside(mx, my, x, y, 109, 24) ? CYAN : BORDER);
        head(c, p.player, x + 4, y + 4);
        String badge = p.up ? "UP" : "DOWN";
        int color = p.up ? UP : DOWN;
        int bw = font().width(badge) + 4;
        panel(c, x + 106 - bw, y + 12, bw, 11, alpha(color, 0x33), color);
        text(c, badge, x + 108 - bw, y + 14, color);
        text(c, fit(p.player, 81), x + 24, y + 3, TEXT);
        text(c, fit(Money.signed(pnl), 77 - bw), x + 24, y + 14, pnl > 0 ? UP : pnl < 0 ? DOWN : MUTED);
    }

    private static final Map<String, ResolvableProfile> PROFILES = new HashMap<>();

    /** The game looks the skin up by name and shows a default head until it has it. */
    private static void head(GuiGraphicsExtractor c, String name, int x, int y) {
        var connection = Minecraft.getInstance().getConnection();
        var online = connection == null ? null : connection.getPlayerInfo(name);
        if (online != null) {
            PlayerFaceExtractor.extractRenderState(c, online.getSkin(), x, y, 16);
        } else {
            PlayerFaceExtractor.extractRenderState(c,
                    PROFILES.computeIfAbsent(name, ResolvableProfile::createUnresolved), x, y, 16);
        }
    }

    /** Scrolls right to left, drawing only whole glyphs so no scissor is needed under matrix scaling. */
    private static void ticker(GuiGraphicsExtractor c, List<Market.Event> events, int x, int y, int w, long now) {
        if (events.isEmpty()) {
            text(c, "No trades yet", x, y, MUTED);
            return;
        }
        int length = 0;
        for (Market.Event e : events) length += font().width(e.text() + "   ");
        int loop = Math.max(length, w);
        int offset = (int) ((now / 30) % loop);
        for (int copy = 0; copy < 2; copy++) {
            int cx = x - offset + copy * loop;
            for (Market.Event e : events) {
                String s = e.text() + "   ";
                for (int i = 0; i < s.length(); i++) {
                    String ch = String.valueOf(s.charAt(i));
                    int cw = font().width(ch);
                    if (cx >= x && cx + cw <= x + w) text(c, ch, cx, y, e.up() ? UP : DOWN);
                    cx += cw;
                }
            }
        }
    }

    private static void drawToast(GuiGraphicsExtractor c, int sw, long now, boolean open) {
        if (now - ModState.toastAt > 2500 || ModState.toast.isEmpty()) return;
        int w = font().width(ModState.toast) + 12;
        int x = open ? Math.max(MARGIN, panelX - w - 4) : sw - w - MARGIN;
        int y = open ? MARGIN : MARGIN + PILL_H + 4;
        c.nextStratum(); // above item icons
        panel(c, x, y, w, 16, 0xF20F1117, ModState.toastUp ? UP : DOWN);
        text(c, ModState.toast, x + 6, y + 4, TEXT);
    }

    private static void divider(GuiGraphicsExtractor c, int y) {
        c.fill(1, y, W - 1, y + 1, BORDER);
    }

    private static void button(GuiGraphicsExtractor c, int x, int y, double mx, double my) {
        boolean hover = inside(mx, my, x, y, 12, 12);
        panel(c, x, y, 12, 12, hover ? HOVER : 0, hover ? CYAN : BORDER);
    }

    private static void gear(GuiGraphicsExtractor c, int x, int y) {
        c.fill(x + 3, y, x + 5, y + 8, MUTED);
        c.fill(x, y + 3, x + 8, y + 5, MUTED);
        c.fill(x + 1, y + 1, x + 7, y + 7, MUTED);
        c.fill(x + 3, y + 3, x + 5, y + 5, 0xFF0F1117);
    }
}
