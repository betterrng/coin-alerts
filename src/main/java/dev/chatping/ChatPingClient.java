package dev.chatping;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public class ChatPingClient implements ClientModInitializer {
    static Config config;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        Alerts.createFolder();

        // Player chat.
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) -> check(message));
        // Server and plugin messages (many servers send player chat this way too).
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            // Skip the action bar, and our own error messages so they can't loop.
            if (!overlay && !message.getString().startsWith("[ChatPing]")) check(message);
        });
    }

    private static void check(Component message) {
        if (!config.enabled || config.webhook.isEmpty()) return;
        String text = Boosters.plain(message.getString());

        // Booster announcements are controlled only by the squares.
        Boosters.Hit hit = Boosters.find(text);
        if (hit != null) {
            if (config.boosters.contains(hit.key())) {
                String role = config.boosterRoles.get(hit.type());
                send(role == null ? config.target : "role:" + role, Alerts.booster(hit));
            }
            return;
        }

        String lower = text.toLowerCase(Locale.ROOT);
        for (String sentence : config.sentences) {
            if (lower.contains(Boosters.plain(sentence).toLowerCase(Locale.ROOT))) {
                send(text);
                return; // one ping per chat line, even if two sentences match
            }
        }
    }

    static void send(String text) {
        send(config.target, Alerts.chat(text));
    }

    static void send(String target, Discord.Alert alert) {
        Discord.send(config.webhook, target, alert, error -> {
            Minecraft client = Minecraft.getInstance();
            client.execute(() -> {
                if (client.player != null) {
                    client.player.sendSystemMessage(Component.literal("[ChatPing] " + error));
                }
            });
        });
    }
}
