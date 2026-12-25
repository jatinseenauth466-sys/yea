package dev.itemstockhud.ui;

import dev.itemstockhud.ModState;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

import static dev.itemstockhud.ui.Draw.*;

public final class SettingsScreen extends Screen {
    private static final int W = 192, H = 212;
    private int x, y;
    private boolean dragging;
    private long resetArmedAt = -10_000;

    public SettingsScreen() {
        super(Component.literal("ItemStockHUD settings"));
    }

    @Override
    protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor c, int mouseX, int mouseY, float delta) {
        c.fill(0, 0, width, height, 0x66000000); // flat dim, no blur
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor c, int mx, int my, float delta) {
        panel(c, x, y, W, H, PANEL, BORDER);
        text(c, "Market settings", x + 8, y + 7, TEXT);
        text(c, "x", x + W - 13, y + 7, inside(mx, my, x + W - 18, y + 3, 15, 15) ? CYAN : MUTED);
        c.fill(x + 1, y + 20, x + W - 1, y + 21, BORDER);

        text(c, "Mod enabled", x + 8, y + 28, TEXT);
        int tx = x + W - 36;
        panel(c, tx, y + 26, 28, 12, ModState.enabled ? alpha(UP, 0x55) : 0x66000000, ModState.enabled ? UP : BORDER);
        int knob = ModState.enabled ? tx + 18 : tx + 2;
        c.fill(knob, y + 28, knob + 8, y + 36, ModState.enabled ? UP : MUTED);

        text(c, "Sensitivity", x + 8, y + 46, TEXT);
        right(c, String.format(Locale.ROOT, "%.1fx", ModState.sensitivity), x + W - 8, y + 46, CYAN);
        c.fill(x + 8, y + 61, x + W - 8, y + 63, BORDER);
        int sx = x + 8 + (int) ((ModState.sensitivity - 0.1) / 2.9 * (W - 20));
        c.fill(x + 8, y + 61, sx, y + 63, CYAN);
        c.fill(sx, y + 57, sx + 4, y + 67, TEXT);

        button(c, "Use item in hand", y + 74, mx, my, TEXT);
        button(c, ModState.now() - resetArmedAt < 3000 ? "Click again to reset" : "Reset market", y + 92, mx, my, DOWN);

        text(c, "Or pick from inventory", x + 8, y + 114, MUTED);
        ItemStack tooltip = ItemStack.EMPTY;
        for (int slot = 0; slot < 36; slot++) {
            int[] p = slotPos(slot);
            ItemStack stack = stack(slot);
            boolean hover = inside(mx, my, p[0], p[1], 18, 18);
            boolean chosen = !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, ModState.item);
            panel(c, p[0], p[1], 19, 19, hover ? HOVER : 0x44000000, chosen ? UP : hover ? CYAN : BORDER);
            if (!stack.isEmpty()) {
                c.item(stack, p[0] + 1, p[1] + 1);
                if (hover) tooltip = stack;
            }
        }
        text(c, fit("Trading: " + ModState.itemName, W - 16), x + 8, y + H - 12, TEXT);
        if (!tooltip.isEmpty()) c.setTooltipForNextFrame(font, tooltip, mx, my);
    }

    private void button(GuiGraphicsExtractor c, String label, int by, int mx, int my, int color) {
        boolean hover = inside(mx, my, x + 8, by, W - 16, 15);
        panel(c, x + 8, by, W - 16, 15, hover ? HOVER : 0x44000000, hover ? CYAN : BORDER);
        text(c, label, x + (W - font().width(label)) / 2, by + 4, color);
    }

    /** Main inventory on top, hotbar (slots 0-8) at the bottom, as in vanilla. */
    private int[] slotPos(int slot) {
        int row = slot < 9 ? 3 : slot / 9 - 1;
        return new int[]{x + 10 + (slot % 9) * 19, y + 124 + row * 19};
    }

    private ItemStack stack(int slot) {
        return minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getInventory().getItem(slot);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        double mx = event.x(), my = event.y();
        if (inside(mx, my, x + W - 18, y + 3, 15, 15)) {
            onClose();
        } else if (inside(mx, my, x + W - 36, y + 26, 28, 12)) {
            ModState.enabled = !ModState.enabled;
            if (!ModState.enabled) ModState.expanded = false;
            ModState.click();
        } else if (inside(mx, my, x + 8, y + 55, W - 16, 14)) {
            dragging = true;
            slide(mx);
        } else if (inside(mx, my, x + 8, y + 74, W - 16, 15)) {
            if (minecraft.player != null && !ModState.selectItem(minecraft.player.getMainHandItem())) {
                ModState.toast("Your main hand is empty", false);
            }
        } else if (inside(mx, my, x + 8, y + 92, W - 16, 15)) {
            if (ModState.now() - resetArmedAt < 3000) {
                ModState.reset();
                resetArmedAt = -10_000;
            } else {
                resetArmedAt = ModState.now();
                ModState.click();
            }
        } else {
            for (int slot = 0; slot < 36; slot++) {
                int[] p = slotPos(slot);
                if (inside(mx, my, p[0], p[1], 18, 18)) ModState.selectItem(stack(slot));
            }
        }
        return true;
    }

    private void slide(double mx) {
        double t = Math.max(0, Math.min(1, (mx - x - 8) / (W - 20)));
        ModState.sensitivity = Math.round((0.1 + t * 2.9) * 10) / 10.0;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) slide(event.x());
        return dragging;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return true;
    }

    @Override
    public void removed() {
        ModState.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
