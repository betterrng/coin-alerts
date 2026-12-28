package dev.chatping;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class ConfigScreen extends Screen {
    private enum Mode {
        NOBODY("Nobody"), USER("A user"), ROLE("A role"), EVERYONE("Everyone");

        final String label;

        Mode(String label) {
            this.label = label;
        }

        boolean needsId() {
            return this == USER || this == ROLE;
        }
    }

    private final Screen parent;
    private final Config config = ChatPingClient.config;

    // Kept in fields so they survive when the screen is rebuilt.
    private Mode mode;
    private String id = "";
    private String draft = "";
    private int page;

    public ConfigScreen(Screen parent) {
        super(Component.literal("Chat Ping settings"));
        this.parent = parent;

        if (config.target.equals("everyone")) {
            mode = Mode.EVERYONE;
        } else if (config.target.startsWith("role:")) {
            mode = Mode.ROLE;
            id = config.target.substring("role:".length());
        } else if (!config.target.isEmpty()) {
            mode = Mode.USER;
            id = config.target;
        } else {
            mode = Mode.NOBODY;
        }
    }

    @Override
    protected void init() {
        int left = width / 2 - 150;

        label(left, 8, "Chat Ping settings");
        addRenderableWidget(Button.builder(Component.literal("Boosters..."),
                        button -> minecraft.gui.setScreen(new BoosterScreen(this)))
                .bounds(left + 200, 3, 100, 20).build());

        // Webhook
        StringWidget webhookLabel = label(left, 26, webhookStatus(config.webhook));
        EditBox webhook = new EditBox(font, left, 37, 300, 20, Component.literal("Webhook URL"));
        webhook.setMaxLength(250);
        webhook.setValue(config.webhook);
        addRenderableWidget(webhook);

        // Who to ping
        StringWidget pingLabel = label(left, 63, pingStatus());
        addRenderableWidget(Button.builder(Component.literal("Ping: " + mode.label), button -> {
            mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
            saveTarget();
            rebuildWidgets();
        }).bounds(left, 74, 100, 20).build());

        EditBox idBox = new EditBox(font, left + 105, 74, 195, 20, Component.literal("Discord ID"));
        idBox.setMaxLength(20);
        idBox.setValue(id);
        idBox.setResponder(value -> {
            id = value.trim();
            saveTarget();
            pingLabel.setMessage(Component.literal(pingStatus()));
        });
        idBox.active = mode.needsId();
        idBox.setEditable(mode.needsId());
        addRenderableWidget(idBox);

        // Add a sentence
        label(left, 100, "Sentences that trigger a ping");
        EditBox sentence = new EditBox(font, left, 111, 245, 20, Component.literal("New sentence"));
        sentence.setMaxLength(256);
        sentence.setValue(draft);
        sentence.setResponder(value -> draft = value);
        addRenderableWidget(sentence);
        addRenderableWidget(Button.builder(Component.literal("Add"), button -> {
            String text = draft.trim();
            if (text.isEmpty()) return;
            config.sentences.add(text);
            config.save();
            draft = "";
            page = Integer.MAX_VALUE; // jump to the page with the new one
            rebuildWidgets();
        }).bounds(left + 250, 111, 50, 20).build());

        // The list, split into pages so it fits any window size
        int perPage = Math.max(1, (height - 56 - 136) / 22);
        int pages = Math.max(1, (config.sentences.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));

        int y = 136;
        int end = Math.min(config.sentences.size(), (page + 1) * perPage);
        for (int i = page * perPage; i < end; i++) {
            int index = i;
            String text = config.sentences.get(i);
            String shown = font.width(text) <= 235 ? text : font.plainSubstrByWidth(text, 225) + "...";
            label(left, y + 6, shown);
            addRenderableWidget(Button.builder(Component.literal("Remove"), button -> {
                config.sentences.remove(index);
                config.save();
                rebuildWidgets();
            }).bounds(left + 240, y, 60, 20).build());
            y += 22;
        }

        if (pages > 1) {
            Button previous = Button.builder(Component.literal("< Previous"), button -> {
                page--;
                rebuildWidgets();
            }).bounds(left, height - 52, 100, 20).build();
            previous.active = page > 0;
            addRenderableWidget(previous);

            Button next = Button.builder(Component.literal("Next >"), button -> {
                page++;
                rebuildWidgets();
            }).bounds(left + 200, height - 52, 100, 20).build();
            next.active = page < pages - 1;
            addRenderableWidget(next);
        }

        // Bottom row
        addRenderableWidget(Button.builder(Component.literal("Pings: " + (config.enabled ? "ON" : "OFF")), button -> {
            config.enabled = !config.enabled;
            config.save();
            rebuildWidgets();
        }).bounds(left, height - 28, 96, 20).build());

        // Only usable in a world, so that errors can be shown in chat.
        Button test = Button.builder(Component.literal("Send test"),
                        button -> ChatPingClient.send("Test ping from Minecraft"))
                .bounds(left + 102, height - 28, 96, 20).build();
        test.active = minecraft.player != null && !config.webhook.isEmpty();
        addRenderableWidget(test);

        addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
                .bounds(left + 204, height - 28, 96, 20).build());

        webhook.setResponder(value -> {
            String url = value.trim();
            config.webhook = url.matches("https://(discord|discordapp)\\.com/api/webhooks/\\d+/[\\w-]+") ? url : "";
            config.save();
            webhookLabel.setMessage(Component.literal(
                    !url.isEmpty() && config.webhook.isEmpty() ? "Webhook URL - not valid" : webhookStatus(config.webhook)));
            test.active = minecraft.player != null && !config.webhook.isEmpty();
        });
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private StringWidget label(int x, int y, String text) {
        return addRenderableWidget(new StringWidget(x, y, y >= 136 ? 235 : y == 8 ? 190 : 300, 9, Component.literal(text), font));
    }

    private static String webhookStatus(String webhook) {
        return webhook.isEmpty() ? "Webhook URL - paste it here" : "Webhook URL - saved";
    }

    private String pingStatus() {
        if (!mode.needsId()) return "Who gets pinged";
        String kind = mode == Mode.ROLE ? "role" : "user";
        return id.matches("\\d{17,20}") ? "Who gets pinged - " + kind + " ID saved" : "Enter the " + kind + " ID";
    }

    private void saveTarget() {
        boolean valid = id.matches("\\d{17,20}");
        config.target = switch (mode) {
            case NOBODY -> "";
            case EVERYONE -> "everyone";
            case USER -> valid ? id : "";
            case ROLE -> valid ? "role:" + id : "";
        };
        config.save();
    }
}
