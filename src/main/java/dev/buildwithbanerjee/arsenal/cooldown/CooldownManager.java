package dev.buildwithbanerjee.arsenal.cooldown;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks ability cooldowns. Cooldowns can be per player or server wide ("global"), and are saved to
 * data/cooldowns.yml so long cooldowns (like the 30 minute weather change) survive restarts.
 */
public class CooldownManager {

    private final ArsenalPlugin plugin;
    private final Map<UUID, Map<String, Long>> players = new ConcurrentHashMap<>();
    private final Map<String, Long> global = new ConcurrentHashMap<>();
    private final File file;

    public CooldownManager(ArsenalPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/cooldowns.yml");
    }

    /** @return milliseconds left, or 0 when ready. */
    public long remaining(UUID player, String key, boolean isGlobal) {
        long now = System.currentTimeMillis();
        Long expiry = isGlobal ? global.get(key) : players.getOrDefault(player, Map.of()).get(key);
        if (expiry == null || expiry <= now) {
            return 0;
        }
        return expiry - now;
    }

    public void set(UUID player, String key, long millis, boolean isGlobal) {
        if (millis <= 0) {
            return;
        }
        long expiry = System.currentTimeMillis() + millis;
        if (isGlobal) {
            global.put(key, expiry);
        } else {
            players.computeIfAbsent(player, id -> new ConcurrentHashMap<>()).put(key, expiry);
        }
    }

    /** Removes a cooldown completely, used when an ability cannot execute. */
    public void clear(UUID player, String key, boolean isGlobal) {
        if (isGlobal) {
            global.remove(key);
            return;
        }
        Map<String, Long> playerCooldowns = players.get(player);
        if (playerCooldowns != null) {
            playerCooldowns.remove(key);
            if (playerCooldowns.isEmpty()) {
                players.remove(player, playerCooldowns);
            }
        }
    }

    public void reset(UUID player) {
        players.remove(player);
    }

    public void resetGlobal() {
        global.clear();
    }

    public void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        long now = System.currentTimeMillis();
        ConfigurationSection g = yaml.getConfigurationSection("global");
        if (g != null) {
            for (String key : g.getKeys(false)) {
                long expiry = g.getLong(key);
                if (expiry > now) {
                    global.put(key, expiry);
                }
            }
        }
        ConfigurationSection p = yaml.getConfigurationSection("players");
        if (p != null) {
            for (String id : p.getKeys(false)) {
                ConfigurationSection section = p.getConfigurationSection(id);
                if (section == null) {
                    continue;
                }
                UUID uuid;
                try {
                    uuid = UUID.fromString(id);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                Map<String, Long> map = new ConcurrentHashMap<>();
                for (String key : section.getKeys(false)) {
                    long expiry = section.getLong(key);
                    if (expiry > now) {
                        map.put(key, expiry);
                    }
                }
                if (!map.isEmpty()) {
                    players.put(uuid, map);
                }
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        long now = System.currentTimeMillis();
        long minimum = plugin.getConfig().getLong("cooldowns.save-longer-than-seconds", 60) * 1000L;
        for (Map.Entry<String, Long> e : global.entrySet()) {
            if (e.getValue() - now > minimum) {
                yaml.set("global." + e.getKey(), e.getValue());
            }
        }
        for (Map.Entry<UUID, Map<String, Long>> p : players.entrySet()) {
            Map<String, Long> keep = new HashMap<>();
            for (Map.Entry<String, Long> e : p.getValue().entrySet()) {
                if (e.getValue() - now > minimum) {
                    keep.put(e.getKey(), e.getValue());
                }
            }
            for (Map.Entry<String, Long> e : keep.entrySet()) {
                yaml.set("players." + p.getKey() + "." + e.getKey(), e.getValue());
            }
        }
        File parent = file.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning("Could not create data folder for cooldowns");
            return;
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save cooldowns: " + e.getMessage());
        }
    }
}
