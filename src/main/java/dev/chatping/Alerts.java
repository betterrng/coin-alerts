package dev.chatping;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Builds the Discord embeds and finds the picture for each booster. */
public final class Alerts {
    /** Put resource.png, coin.png and infinity.png in here. */
    public static final Path PICTURES = FabricLoader.getInstance().getConfigDir().resolve("chatping-pictures");
    private static final List<String> FILE_TYPES = List.of("png", "jpg", "jpeg", "gif");

    private Alerts() {}

    public static void createFolder() {
        try {
            Files.createDirectories(PICTURES);
        } catch (IOException e) {
            System.err.println("[chatping] Could not create " + PICTURES + ": " + e);
        }
    }

    /** The picture for this booster type, or null if there is none. */
    public static Path picture(String type) {
        for (String fileType : FILE_TYPES) {
            Path file = PICTURES.resolve(type + "." + fileType);
            if (Files.isRegularFile(file)) return file;
        }
        return null;
    }

    public static Discord.Alert booster(Boosters.Hit hit) {
        String name = Character.toUpperCase(hit.type().charAt(0)) + hit.type().substring(1);
        String emoji = switch (hit.type()) {
            case "coin" -> "\uD83E\uDE99";     // coin
            case "resource" -> "\uD83D\uDCE6"; // box
            default -> "\u267E\uFE0F";          // infinity sign
        };
        int color = switch (hit.type()) {
            case "coin" -> 0xF1C40F;     // gold
            case "resource" -> 0x2ECC71; // green
            default -> 0x1ABC9C;         // teal
        };
        String summary = hit.multiplier() + "x " + name + " booster is active!";
        return new Discord.Alert(summary,
                emoji + " " + name + " Booster activated!",
                "## " + hit.multiplier() + "x\nThe **" + name + " Booster** is now running.",
                color, picture(hit.type()));
    }

    /** For your own sentences, and the test button. */
    public static Discord.Alert chat(String line) {
        String safe = line.replace('`', '\'');
        if (safe.length() > 1500) safe = safe.substring(0, 1500);
        return new Discord.Alert("Chat alert", "\uD83D\uDD14 Chat alert",
                "```\n" + safe + "\n```", 0x5865F2, null);
    }
}
