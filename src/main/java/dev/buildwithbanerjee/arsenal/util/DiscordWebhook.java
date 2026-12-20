package dev.buildwithbanerjee.arsenal.util;

import org.bukkit.ChatColor;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Posts plain messages to a Discord channel webhook, off the main thread.
 */
public class DiscordWebhook {

    private final JavaPlugin plugin;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public DiscordWebhook(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * @param type which toggle to check under discord.send (for example "event-start", "ultimates")
     */
    public void send(String type, String message) {
        if (!plugin.getConfig().getBoolean("discord.enabled", false)
                || !plugin.getConfig().getBoolean("discord.send." + type, true)) {
            return;
        }
        String url = plugin.getConfig().getString("discord.webhook-url", "");
        if (url == null || !url.startsWith("https://")) {
            return;
        }
        String clean = ChatColor.stripColor(Text.color(message));
        if (clean == null || clean.isBlank()) {
            return;
        }
        String username = plugin.getConfig().getString("discord.username", "ArsenalCore");
        String json = "{\"username\":\"" + escape(username) + "\",\"content\":\"" + escape(clean) + "\","
                + "\"allowed_mentions\":{\"parse\":[]}}";
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        client.sendAsync(request, HttpResponse.BodyHandlers.discarding()).exceptionally(e -> {
            plugin.getLogger().warning("Discord webhook failed: " + e.getMessage());
            return null;
        });
    }

    private static String escape(String s) {
        StringBuilder out = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '"') {
                out.append("\\\"");
            } else if (c == '\\') {
                out.append("\\\\");
            } else if (c == '\n') {
                out.append("\\n");
            } else if (c < 0x20) {
                out.append(' ');
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
