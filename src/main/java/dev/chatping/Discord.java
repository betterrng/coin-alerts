package dev.chatping;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Sends webhook messages one at a time on a background thread, so the game never freezes. */
public final class Discord {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private static final ExecutorService QUEUE = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "chatping-discord");
        thread.setDaemon(true);
        return thread;
    });

    private Discord() {}

    public static void send(String webhook, String target, String text, Consumer<String> onError) {
        QUEUE.submit(() -> {
            try {
                post(webhook, body(target, text), onError);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                // Don't include the exception message: it can contain the secret webhook URL.
                onError.accept("Could not reach Discord (" + e.getClass().getSimpleName() + ")");
            }
        });
    }

    static String body(String target, String text) {
        JsonObject json = new JsonObject();
        JsonObject mentions = new JsonObject();
        JsonArray parse = new JsonArray();
        String ping = "";

        if (target.equals("everyone")) {
            ping = "@everyone ";
            parse.add("everyone");
        } else if (target.startsWith("role:")) {
            String role = target.substring("role:".length());
            ping = "<@&" + role + "> ";
            JsonArray roles = new JsonArray();
            roles.add(role);
            mentions.add("roles", roles);
        } else if (!target.isEmpty()) {
            ping = "<@" + target + "> ";
            JsonArray users = new JsonArray();
            users.add(target);
            mentions.add("users", users);
        }
        // Only the chosen target can be pinged, whatever the chat line says.
        mentions.add("parse", parse);

        String safe = text.replace('`', '\'');
        if (safe.length() > 1500) safe = safe.substring(0, 1500);

        json.addProperty("username", "Chat Ping");
        json.addProperty("content", ping + "`" + safe + "`");
        json.add("allowed_mentions", mentions);
        return json.toString();
    }

    private static void post(String webhook, String body, Consumer<String> onError) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(webhook))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        for (int attempt = 0; attempt < 5; attempt++) {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) return;
            if (status != 429) {
                onError.accept("Discord refused the message (HTTP " + status + ")");
                return;
            }
            // Too many messages at once: wait as long as Discord asks, then retry.
            double seconds = JsonParser.parseString(response.body())
                    .getAsJsonObject().get("retry_after").getAsDouble();
            Thread.sleep((long) (seconds * 1000) + 250);
        }
        onError.accept("Discord is rate limiting, one ping was dropped");
    }
}
