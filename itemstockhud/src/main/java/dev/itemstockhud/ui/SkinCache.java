package dev.itemstockhud.ui;

import com.google.gson.JsonParser;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Util;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Skins by name: the tab list first, then an async Mojang lookup. Null means "draw the fallback". */
final class SkinCache {
    private static final Map<String, SkinTextures> FOUND = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> REQUESTED = new ConcurrentHashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private SkinCache() {}

    static SkinTextures get(String name) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() != null) {
            PlayerListEntry entry = client.getNetworkHandler().getPlayerListEntry(name);
            if (entry != null) return entry.getSkinTextures();
        }
        String key = name.toLowerCase(Locale.ROOT);
        SkinTextures skin = FOUND.get(key);
        // Bedrock names (leading '.') have no Java profile.
        if (skin == null && !name.startsWith(".") && REQUESTED.putIfAbsent(key, true) == null) {
            Util.getIoWorkerExecutor().execute(() -> fetch(client, name, key));
        }
        return skin;
    }

    private static void fetch(MinecraftClient client, String name, String key) {
        try {
            HttpRequest request = HttpRequest.newBuilder(
                            URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                    .timeout(Duration.ofSeconds(5)).build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return;
            String id = JsonParser.parseString(response.body()).getAsJsonObject().get("id").getAsString();
            UUID uuid = UUID.fromString(id.replaceFirst("(.{8})(.{4})(.{4})(.{4})(.{12})", "$1-$2-$3-$4-$5"));
            ProfileResult result = client.getSessionService().fetchProfile(uuid, true);
            if (result == null) return;
            client.execute(() -> client.getSkinProvider().fetchSkinTextures(result.profile())
                    .thenRun(() -> client.execute(() ->
                            FOUND.put(key, client.getSkinProvider().getSkinTextures(result.profile())))));
        } catch (Exception e) {
            System.err.println("[ItemStockHUD] Skin lookup failed for " + name + ": " + e);
        }
    }
}
