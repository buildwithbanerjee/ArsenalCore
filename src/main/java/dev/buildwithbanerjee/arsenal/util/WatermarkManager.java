package dev.buildwithbanerjee.arsenal.util;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

/**
 * Periodically displays a small, clickable ArsenalCore developer credit in server chat.
 */
public final class WatermarkManager {

    private static final long TICKS_PER_MINUTE = 20L * 60L;

    private final ArsenalPlugin plugin;
    private BukkitTask task;

    public WatermarkManager(ArsenalPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();

        if (!plugin.getConfig().getBoolean("watermark.enabled", true)) {
            return;
        }

        long intervalMinutes = Math.max(1L,
                plugin.getConfig().getLong("watermark.interval-minutes", 120L));
        long intervalTicks = intervalMinutes * TICKS_PER_MINUTE;

        // The first message is sent after a full interval, not immediately on startup.
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::broadcast, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void broadcast() {
        if (Bukkit.getOnlinePlayers().isEmpty()) {
            return;
        }

        String title = plugin.getConfig().getString("watermark.title", "⚔ ArsenalCore");
        String credit = plugin.getConfig().getString(
                "watermark.credit", "Made by the developers of Zyro Client");
        String discordLabel = plugin.getConfig().getString("watermark.discord-label", "Join our Discord");
        String discordUrl = plugin.getConfig().getString(
                "watermark.discord-url", "https://discord.gg/M4JHKVfuAg");

        Component message = Component.text(title, NamedTextColor.DARK_AQUA, TextDecoration.BOLD)
                .append(Component.text("  •  ", NamedTextColor.DARK_GRAY))
                .append(Component.text(credit, NamedTextColor.GRAY))
                .append(Component.newline())
                .append(Component.text(discordLabel, NamedTextColor.AQUA, TextDecoration.UNDERLINED)
                        .clickEvent(ClickEvent.openUrl(discordUrl))
                        .hoverEvent(HoverEvent.showText(
                                Component.text("Open the Zyro community Discord", NamedTextColor.GRAY))));

        Bukkit.broadcast(message);
    }
}
