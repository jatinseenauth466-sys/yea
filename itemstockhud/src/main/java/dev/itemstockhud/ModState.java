package dev.itemstockhud;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.itemstockhud.market.Market;
import dev.itemstockhud.market.Money;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;

public final class ModState {
    public static final Market MARKET = new Market();

    public static boolean enabled = true;
    public static boolean expanded = false;
    public static double sensitivity = 1.0;

    public static ItemStack item = ItemStack.EMPTY;
    public static String itemName = "No item set";
    public static String itemId = "";

    public static String toast = "";
    public static boolean toastUp = true;
    public static long toastAt = -10_000;

    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("itemstockhud.json");

    private ModState() {}

    public static long now() {
        return Util.getMeasuringTimeMs();
    }

    /** Payments only count while the mod is on and the terminal is open. */
    public static boolean detecting() {
        return enabled && expanded;
    }

    public static void toggleExpanded() {
        if (!enabled) {
            toast("Mod is off: use /stock settings", false);
            return;
        }
        expanded = !expanded;
        click();
    }

    public static boolean selectItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        item = stack.copyWithCount(1);
        itemName = item.getName().getString();
        itemId = Registries.ITEM.getId(item.getItem()).toString();
        click();
        return true;
    }

    public static void reset() {
        MARKET.reset();
        toast("Market reset", true);
        click();
    }

    public static void trade(String player, double amount, boolean up) {
        MARKET.trade(player, amount, up, sensitivity, now());
        toast(player + (up ? " UP " : " DOWN ") + Money.compact(amount), up);
        if (up) play(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.4f);
        else play(SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), 0.7f);
    }

    public static boolean close(String player) {
        return MARKET.close(player, now()).map(p -> {
            toast(p.player + " closed " + Money.signed(p.lockedPnl), p.lockedPnl >= 0);
            play(SoundEvents.BLOCK_NOTE_BLOCK_CHIME.value(), 1.2f);
            return true;
        }).orElse(false);
    }

    public static void toast(String text, boolean up) {
        toast = text;
        toastUp = up;
        toastAt = now();
    }

    public static void click() {
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    private static void play(SoundEvent sound, float pitch) {
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(sound, pitch, 0.8f));
    }

    public static void load() {
        try {
            if (!Files.exists(CONFIG)) return;
            JsonObject o = new Gson().fromJson(Files.readString(CONFIG), JsonObject.class);
            enabled = o.get("enabled").getAsBoolean();
            sensitivity = Math.max(0.1, Math.min(3.0, o.get("sensitivity").getAsDouble()));
        } catch (Exception e) {
            System.err.println("[ItemStockHUD] Could not read config: " + e);
        }
    }

    public static void save() {
        JsonObject o = new JsonObject();
        o.addProperty("enabled", enabled);
        o.addProperty("sensitivity", sensitivity);
        try {
            Files.writeString(CONFIG, o.toString());
        } catch (Exception e) {
            System.err.println("[ItemStockHUD] Could not save config: " + e);
        }
    }
}
