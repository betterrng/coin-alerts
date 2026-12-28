package dev.chatping;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;

/** Builds the Discord embeds and finds the picture for each booster. */
public final class Alerts {
    /** One picture per booster, such as coin-2.5.png. */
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

    /** The picture for this booster, or null if there is none. */
    public static Path picture(Boosters.Hit hit) {
        for (String fileType : FILE_TYPES) {
            Path file = PICTURES.resolve(hit.type() + "-" + hit.multiplier() + "." + fileType);
            if (Files.isRegularFile(file)) return file;
        }
        return null;
    }

    /** Copies the dropped file in. Returns a message for the screen. */
    public static String setPicture(Boosters.Hit hit, Path source) {
        String file = source.getFileName().toString().toLowerCase(Locale.ROOT);
        String fileType = file.substring(file.lastIndexOf('.') + 1);
        if (!FILE_TYPES.contains(fileType)) return "Use a PNG, JPG or GIF picture";
        try {
            if (Files.size(source) > 8 * 1024 * 1024) return "That picture is over 8 MB";
            Path target = PICTURES.resolve(hit.type() + "-" + hit.multiplier() + "." + fileType);
            createFolder();
            // Dropping the file that is already in place must not delete it.
            if (Files.exists(target) && Files.isSameFile(source, target)) return "Picture saved";
            removePicture(hit);
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            return "Picture saved";
        } catch (IOException e) {
            return "Could not copy that picture";
        }
    }

    public static void removePicture(Boosters.Hit hit) throws IOException {
        for (String fileType : FILE_TYPES) {
            Files.deleteIfExists(PICTURES.resolve(hit.type() + "-" + hit.multiplier() + "." + fileType));
        }
    }

    public static String name(String type) {
        return Character.toUpperCase(type.charAt(0)) + type.substring(1);
    }

    public static Discord.Alert booster(Boosters.Hit hit) {
        String name = name(hit.type());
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
                color, picture(hit));
    }

    /** For your own sentences, and the test button. */
    public static Discord.Alert chat(String line) {
        String safe = line.replace('`', '\'');
        if (safe.length() > 1500) safe = safe.substring(0, 1500);
        return new Discord.Alert("Chat alert", "\uD83D\uDD14 Chat alert",
                "```\n" + safe + "\n```", 0x5865F2, null);
    }
}
