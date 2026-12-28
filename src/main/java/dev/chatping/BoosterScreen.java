package dev.chatping;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.HashMap;
import java.util.Map;

public class BoosterScreen extends Screen {
    private final Screen parent;
    private final Config config = ChatPingClient.config;
    // What is typed in each role box, kept when the screen is rebuilt.
    private final Map<String, String> typed = new HashMap<>();

    public BoosterScreen(Screen parent) {
        super(Component.literal("Booster pings"));
        this.parent = parent;
        typed.putAll(config.boosterRoles);
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        label(left, 8, "Booster pings - click a square to turn it on or off");

        int y = 24;
        for (String type : Boosters.TYPES) {
            String name = Character.toUpperCase(type.charAt(0)) + type.substring(1) + " boost";
            label(left, y, name + (Alerts.picture(type) == null ? " - no picture" : " - picture added"));

            int x = left;
            for (String multiplier : Boosters.MULTIPLIERS) {
                String key = type + ":" + multiplier;
                boolean on = config.boosters.contains(key);
                // \u00a7a is green, \u00a77 is grey, \u2714 is a tick.
                String text = (on ? "\u00a7a\u2714" : "\u00a77") + multiplier + "x";
                addRenderableWidget(Button.builder(Component.literal(text), button -> {
                    if (!config.boosters.remove(key)) config.boosters.add(key);
                    config.save();
                    rebuildWidgets();
                }).bounds(x, y + 11, 48, 20).build());
                x += 50;
            }

            label(left, y + 39, "Role ID:");
            EditBox role = new EditBox(font, left + 50, y + 34, 190, 18, Component.literal(name + " role ID"));
            role.setMaxLength(20);
            role.setValue(typed.getOrDefault(type, ""));
            role.setResponder(value -> {
                String id = value.trim();
                typed.put(type, id);
                if (id.matches("\\d{17,20}")) {
                    config.boosterRoles.put(type, id);
                } else {
                    config.boosterRoles.remove(type);
                }
                config.save();
            });
            addRenderableWidget(role);

            // Sends a sample alert so you can see how it looks.
            Button test = Button.builder(Component.literal("Test"), button -> {
                String roleId = config.boosterRoles.get(type);
                ChatPingClient.send(roleId == null ? config.target : "role:" + roleId,
                        Alerts.booster(new Boosters.Hit(type, "2")));
            }).bounds(left + 248, y + 33, 50, 20).build();
            test.active = !config.webhook.isEmpty();
            addRenderableWidget(test);
            y += 60;
        }

        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(left + 200, height - 28, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Open pictures folder"), button -> {
            Alerts.createFolder();
            Util.getPlatform().openUri(Alerts.PICTURES.toUri());
        }).bounds(left, height - 28, 190, 20).build());
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private void label(int x, int y, String text) {
        addRenderableWidget(new StringWidget(x, y, font.width(text), 9, Component.literal(text), font));
    }
}
