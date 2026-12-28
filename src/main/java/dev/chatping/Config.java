package dev.chatping;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Saved to config/chatping.json so it survives restarts. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("chatping.json");

    public String webhook = "";
    /** A Discord user ID, "role:" plus a role ID, or "everyone". Empty means no ping, just a message. */
    public String target = "";
    public boolean enabled = true;
    public List<String> sentences = new ArrayList<>();
    /** Ticked squares, such as "coin:2". */
    public Set<String> boosters = new HashSet<>();
    /** Role ID for each booster type, such as "coin". */
    public Map<String, String> boosterRoles = new HashMap<>();

    public static Config load() {
        if (Files.exists(FILE)) {
            try {
                Config saved = GSON.fromJson(Files.readString(FILE), Config.class);
                if (saved != null) return saved;
            } catch (Exception e) {
                System.err.println("[chatping] Could not read " + FILE + ": " + e);
            }
        }
        return new Config();
    }

    public void save() {
        try {
            Files.writeString(FILE, GSON.toJson(this));
        } catch (IOException e) {
            System.err.println("[chatping] Could not write " + FILE + ": " + e);
        }
    }
}
