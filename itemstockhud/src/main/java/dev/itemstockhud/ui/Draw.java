package dev.itemstockhud.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Flat pixel primitives shared by the HUD and the settings screen. */
final class Draw {
    static final int PANEL = 0xD90F1117, BORDER = 0xFF2A2F3D, HOVER = 0x22FFFFFF;
    static final int TEXT = 0xFFE6E9F2, MUTED = 0xFF7D859B;
    static final int UP = 0xFF00FF88, CYAN = 0xFF05D9E8, DOWN = 0xFFFF2A6D;

    private Draw() {}

    static TextRenderer font() {
        return MinecraftClient.getInstance().textRenderer;
    }

    static int alpha(int color, int a) {
        return (color & 0xFFFFFF) | (a << 24);
    }

    /** Fill with a 1px hairline border and notched corners. */
    static void panel(DrawContext c, int x, int y, int w, int h, int fill, int border) {
        c.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        c.fill(x + 1, y, x + w - 1, y + 1, border);
        c.fill(x + 1, y + h - 1, x + w - 1, y + h, border);
        c.fill(x, y + 1, x + 1, y + h - 1, border);
        c.fill(x + w - 1, y + 1, x + w, y + h - 1, border);
    }

    static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(font(), s, x, y, color, false);
    }

    static void right(DrawContext c, String s, int rightX, int y, int color) {
        text(c, s, rightX - font().getWidth(s), y, color);
    }

    static String fit(String s, int width) {
        if (font().getWidth(s) <= width) return s;
        return font().trimToWidth(s, width - font().getWidth("..")) + "..";
    }

    static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
