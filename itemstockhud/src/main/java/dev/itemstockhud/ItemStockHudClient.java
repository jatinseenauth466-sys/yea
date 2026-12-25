package dev.itemstockhud;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.itemstockhud.market.PayParser;
import dev.itemstockhud.ui.HudRenderer;
import dev.itemstockhud.ui.SettingsScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class ItemStockHudClient implements ClientModInitializer {
    private boolean openSettings;

    @Override
    public void onInitializeClient() {
        ModState.load();

        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.itemstockhud.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.itemstockhud"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggle.wasPressed()) ModState.toggleExpanded();
            if (openSettings) { // deferred: the chat screen closes after a command runs
                openSettings = false;
                client.setScreen(new SettingsScreen());
            }
        });

        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.options.hudHidden || client.currentScreen instanceof SettingsScreen) return;
            HudRenderer.render(context);
        });

        // Buttons are clickable while chat is open (the cursor is free there).
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register((s, mouseX, mouseY, button) -> {
                    if (button != 0) return true;
                    HudRenderer.Hit hit = HudRenderer.hit(mouseX, mouseY);
                    switch (hit) {
                        case TOGGLE -> ModState.toggleExpanded();
                        case SETTINGS -> {
                            ModState.click();
                            openSettings = true;
                        }
                        case NONE -> { }
                    }
                    return hit == HudRenderer.Hit.NONE;
                });
            }
        });

        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay || !ModState.detecting()) return;
            String line = message.getString();
            var payment = PayParser.payment(line);
            if (payment.isPresent()) {
                var p = payment.get();
                ModState.trade(p.player(), p.amount(), p.up());
            } else {
                PayParser.close(line).ifPresent(c -> ModState.close(c.player()));
            }
        });

        // Signed player chat (vanilla-style servers). Used only for sell/close, never for payments.
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> {
            if (!ModState.detecting() || sender == null) return;
            String body = signed != null ? signed.getContent().getString() : "";
            if (body.trim().matches("(?i)(sell|close)[\\s!.]*")) ModState.close(sender.getName());
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                literal("stock")
                        .then(literal("toggle").executes(c -> {
                            ModState.toggleExpanded();
                            return 1;
                        }))
                        .then(literal("set").executes(c -> {
                            FabricClientCommandSource source = c.getSource();
                            if (ModState.selectItem(source.getPlayer().getMainHandStack())) {
                                source.sendFeedback(Text.literal("Now trading " + ModState.itemName + " (" + ModState.itemId + ")"));
                            } else {
                                source.sendError(Text.literal("Hold an item in your main hand first."));
                            }
                            return 1;
                        }))
                        .then(literal("reset").executes(c -> {
                            ModState.reset();
                            return 1;
                        }))
                        .then(literal("settings").executes(c -> {
                            openSettings = true;
                            return 1;
                        }))
                        .then(literal("close").then(argument("ign", StringArgumentType.word())
                                .suggests((c, builder) -> {
                                    ModState.MARKET.open().forEach(p -> builder.suggest(p.player));
                                    return builder.buildFuture();
                                })
                                .executes(c -> {
                                    String ign = StringArgumentType.getString(c, "ign");
                                    if (!ModState.close(ign)) {
                                        c.getSource().sendError(Text.literal("No open position for " + ign));
                                    }
                                    return 1;
                                })))
                        .then(literal("info").executes(c -> {
                            c.getSource().sendFeedback(Text.literal(
                                    "[STOCKS] /pay with no decimal (5m) = UP | with a decimal (5.1m) = DOWN | type sell to close"));
                            return 1;
                        }))));
    }
}
