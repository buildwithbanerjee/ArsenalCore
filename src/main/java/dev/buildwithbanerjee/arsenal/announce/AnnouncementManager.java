package dev.buildwithbanerjee.arsenal.announce;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import dev.buildwithbanerjee.arsenal.util.Text;
import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Automatic announcements from announcements.yml, sent in chat, as a title and/or on the action bar.
 */
public class AnnouncementManager {

    private final ArsenalPlugin plugin;
    private final YamlFile file;
    private BukkitTask task;
    private int index = 0;

    public AnnouncementManager(ArsenalPlugin plugin, YamlFile file) {
        this.plugin = plugin;
        this.file = file;
    }

    public void start() {
        stop();
        if (!file.get().getBoolean("settings.enabled", true)) {
            return;
        }
        long interval = Math.max(10, file.get().getLong("settings.interval-seconds", 300)) * 20L;
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::next, interval, interval);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    public List<String> ids() {
        ConfigurationSection s = file.get().getConfigurationSection("announcements");
        return s == null ? new ArrayList<>() : new ArrayList<>(s.getKeys(false));
    }

    private void next() {
        List<String> ids = ids();
        if (ids.isEmpty() || Bukkit.getOnlinePlayers().size() < file.get().getInt("settings.min-players", 1)) {
            return;
        }
        String id;
        if (file.get().getBoolean("settings.random-order", false)) {
            id = ids.get(ThreadLocalRandom.current().nextInt(ids.size()));
        } else {
            index = index % ids.size();
            id = ids.get(index++);
        }
        send(id);
    }

    public boolean send(String id) {
        ConfigurationSection a = file.get().getConfigurationSection("announcements." + id);
        if (a == null) {
            return false;
        }
        String permission = a.getString("permission", "");
        String sound = a.getString("sound", file.get().getString("settings.sound", ""));
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!permission.isEmpty() && !player.hasPermission(permission)) {
                continue;
            }
            if (plugin.board().announcementsMuted(player)) {
                continue;
            }
            Map<String, String> ph = Map.of("player", player.getName(),
                    "online", String.valueOf(Bukkit.getOnlinePlayers().size()));
            for (String line : a.getStringList("lines")) {
                player.sendMessage(Text.color(dev.buildwithbanerjee.arsenal.util.PapiHook.apply(player, Text.replace(line, ph))));
            }
            String title = a.getString("title", "");
            String subtitle = a.getString("subtitle", "");
            if (!title.isEmpty() || !subtitle.isEmpty()) {
                player.showTitle(Title.title(Text.component(Text.replace(title, ph)), Text.component(Text.replace(subtitle, ph)),
                        Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(3), Duration.ofMillis(500))));
            }
            String actionBar = a.getString("actionbar", "");
            if (!actionBar.isEmpty()) {
                player.sendActionBar(Text.component(Text.replace(actionBar, ph)));
            }
            if (sound != null && !sound.isEmpty()) {
                player.playSound(player.getLocation(), sound, 1f, 1f);
            }
        }
        return true;
    }

    /** One-off broadcast typed by an admin. */
    public void broadcast(String message) {
        String format = file.get().getString("settings.broadcast-format", "&8[&c&lBROADCAST&8] &f%message%");
        Bukkit.broadcastMessage(Text.color(format.replace("%message%", message)));
    }
}
