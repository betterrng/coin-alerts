package dev.chatping;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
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
    private static final long MAX_PICTURE_BYTES = 8 * 1024 * 1024;

    /**
     * What one alert looks like.
     *
     * @param summary short text next to the ping, so phone notifications say what happened
     * @param color   the stripe down the side of the embed, as 0xRRGGBB
     * @param picture shown in the corner of the embed, or null
     */
    public record Alert(String summary, String title, String description, int color, Path picture) {}

    private Discord() {}

    public static void send(String webhook, String target, Alert alert, Consumer<String> onError) {
        Instant when = Instant.now();
        QUEUE.submit(() -> {
            try {
                post(webhook, target, alert, when, onError);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Exception e) {
                // Don't include the exception message: it can contain the secret webhook URL.
                onError.accept("Could not reach Discord (" + e.getClass().getSimpleName() + ")");
            }
        });
    }

    static String body(String target, Alert alert, String pictureName, Instant when) {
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

        JsonObject embed = new JsonObject();
        embed.addProperty("title", alert.title());
        embed.addProperty("description", alert.description());
        embed.addProperty("color", alert.color());
        embed.addProperty("timestamp", when.toString());
        JsonObject footer = new JsonObject();
        footer.addProperty("text", "Coin Alerts");
        embed.add("footer", footer);
        if (pictureName != null) {
            JsonObject thumbnail = new JsonObject();
            thumbnail.addProperty("url", "attachment://" + pictureName);
            embed.add("thumbnail", thumbnail);
        }
        JsonArray embeds = new JsonArray();
        embeds.add(embed);

        json.addProperty("username", "Coin Alerts");
        json.addProperty("content", ping + alert.summary());
        json.add("embeds", embeds);
        json.add("allowed_mentions", mentions);
        return json.toString();
    }

    /** A request with the message and the picture file together. */
    private static byte[] multipart(String boundary, String json, String pictureName, byte[] picture)
            throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(("--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"payload_json\"\r\n"
                + "Content-Type: application/json\r\n\r\n"
                + json + "\r\n"
                + "--" + boundary + "\r\n"
                + "Content-Disposition: form-data; name=\"files[0]\"; filename=\"" + pictureName + "\"\r\n"
                + "Content-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(picture);
        out.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private static void post(String webhook, String target, Alert alert, Instant when,
                             Consumer<String> onError) throws Exception {
        Path picture = alert.picture();
        byte[] bytes = null;
        String name = null;
        if (picture != null) {
            try {
                if (Files.size(picture) > MAX_PICTURE_BYTES) {
                    onError.accept("Picture is over 8 MB, sent without it");
                } else {
                    bytes = Files.readAllBytes(picture);
                    name = picture.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
                }
            } catch (IOException e) {
                onError.accept("Could not read the picture, sent without it");
            }
        }

        String json = body(target, alert, name, when);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(webhook))
                .timeout(Duration.ofSeconds(30));
        if (name == null) {
            builder.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json));
        } else {
            String boundary = "chatping" + System.nanoTime();
            builder.header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(multipart(boundary, json, name, bytes)));
        }
        HttpRequest request = builder.build();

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
