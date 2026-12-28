package dev.chatping;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Click a booster, then drag a picture onto the game window. */
public class PictureScreen extends Screen {
    private final Screen parent;
    private final Config config = ChatPingClient.config;
    private Boosters.Hit selected;
    private String status = "";

    public PictureScreen(Screen parent) {
        super(Component.literal("Booster pictures"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;
        label(left, 8, "Booster pictures");
        label(left, 20, "Click a square, then drag a picture onto the game.");

        int y = 34;
        for (String type : Boosters.TYPES) {
            label(left, y, Alerts.name(type) + " boost");
            int x = left;
            for (String multiplier : Boosters.MULTIPLIERS) {
                Boosters.Hit booster = new Boosters.Hit(type, multiplier);
                String text = multiplier + "x";
                // \u00a7e is yellow, \u00a7a is green, \u00a77 is grey, \u2714 is a tick.
                if (booster.equals(selected)) {
                    text = "\u00a7e[" + text + "]";
                } else if (Alerts.picture(booster) != null) {
                    text = "\u00a7a\u2714" + text;
                } else {
                    text = "\u00a77" + text;
                }
                addRenderableWidget(Button.builder(Component.literal(text), button -> {
                    selected = booster;
                    status = "";
                    rebuildWidgets();
                }).bounds(x, y + 10, 42, 20).build());
                x += 43;
            }
            y += 38;
        }

        Path picture = selected == null ? null : Alerts.picture(selected);
        if (selected != null) {
            label(left, 152, "Selected: " + selected.multiplier() + "x " + Alerts.name(selected.type())
                    + (picture == null ? " (no picture)" : " (has a picture)"));
        }
        label(left, 164, status);

        Button remove = Button.builder(Component.literal("Remove picture"), button -> {
            try {
                Alerts.removePicture(selected);
                status = "Picture removed";
            } catch (IOException e) {
                status = "Could not remove the picture";
            }
            rebuildWidgets();
        }).bounds(left, 176, 110, 20).build();
        remove.active = picture != null;
        addRenderableWidget(remove);

        addRenderableWidget(Button.builder(Component.literal("Open folder"), button -> {
            Alerts.createFolder();
            Util.getPlatform().openUri(Alerts.PICTURES.toUri());
        }).bounds(left + 115, 176, 100, 20).build());

        // Sends a sample alert. This really pings.
        Button test = Button.builder(Component.literal("Test"), button -> {
            String role = config.boosterRoles.get(selected.type());
            ChatPingClient.send(role == null ? config.target : "role:" + role, Alerts.booster(selected));
        }).bounds(left + 220, 176, 80, 20).build();
        test.active = selected != null && !config.webhook.isEmpty();
        addRenderableWidget(test);

        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(left + 100, height - 28, 100, 20).build());
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        if (selected == null) {
            status = "Click a square first";
        } else if (paths.size() != 1) {
            status = "Drop one picture at a time";
        } else {
            status = Alerts.setPicture(selected, paths.get(0));
        }
        rebuildWidgets();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private void label(int x, int y, String text) {
        addRenderableWidget(new StringWidget(x, y, font.width(text), 9, Component.literal(text), font));
    }
}
