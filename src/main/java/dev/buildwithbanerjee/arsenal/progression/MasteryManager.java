package dev.buildwithbanerjee.arsenal.progression;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.command.CommandSender;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Persistent per-player, per-weapon mastery progression.
 *
 * XP is stored as a lifetime total. Levels are derived from configurable,
 * steadily increasing thresholds, so changing the level cap never destroys XP.
 */
public final class MasteryManager {

    private final ArsenalPlugin plugin;
    private final File file;
    private final Map<UUID, Map<String, Long>> experience = new HashMap<>();

    public MasteryManager(ArsenalPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "data/mastery.yml");
        load();
    }

    public boolean isEnabled() {
        return plugin.getConfig().getBoolean("mastery.enabled", true);
    }

    public long experience(UUID player, String weaponId) {
        return experience.getOrDefault(player, Map.of()).getOrDefault(weaponId.toLowerCase(), 0L);
    }

    public int level(UUID player, String weaponId) {
        long remaining = experience(player, weaponId);
        int level = 1;
        int cap = Math.max(1, plugin.getConfig().getInt("mastery.max-level", 50));
        while (level < cap) {
            long required = requiredForNextLevel(level);
            if (remaining < required) {
                break;
            }
            remaining -= required;
            level++;
        }
        return level;
    }

    public long experienceIntoLevel(UUID player, String weaponId) {
        long remaining = experience(player, weaponId);
        int level = level(player, weaponId);
        for (int current = 1; current < level; current++) {
            remaining -= requiredForNextLevel(current);
        }
        return remaining;
    }

    public long experienceForNextLevel(UUID player, String weaponId) {
        int current = level(player, weaponId);
        if (current >= Math.max(1, plugin.getConfig().getInt("mastery.max-level", 50))) {
            return 0;
        }
        return requiredForNextLevel(current);
    }

    private long requiredForNextLevel(int currentLevel) {
        long base = Math.max(1L, plugin.getConfig().getLong("mastery.base-xp", 100L));
        long growth = Math.max(0L, plugin.getConfig().getLong("mastery.xp-growth", 50L));
        return base + (long) (currentLevel - 1) * growth;
    }

    public void award(Player player, Weapon weapon, long amount, String source) {
        if (!isEnabled() || amount <= 0 || weapon == null) {
            return;
        }

        UUID uuid = player.getUniqueId();
        String id = weapon.id().toLowerCase();
        int oldLevel = level(uuid, id);
        Map<String, Long> playerData = experience.computeIfAbsent(uuid, ignored -> new HashMap<>());
        playerData.put(id, experience(uuid, id) + amount);
        int newLevel = level(uuid, id);

        if (newLevel > oldLevel) {
            plugin.messages().send(player, "mastery.level-up",
                    "weapon", Text.color(weapon.displayName()),
                    "level", String.valueOf(newLevel));
        } else if (plugin.getConfig().getBoolean("mastery.show-xp-gain", false)) {
            plugin.messages().actionBar(player, "mastery.xp-gain",
                    "amount", String.valueOf(amount), "weapon", weapon.displayName());
        }
    }

    public void show(CommandSender viewer, Player target) {
        String name = target.getName();
        viewer.sendMessage(Text.color("&8&m----------&r &b&lWeapon Mastery &8&m----------"));
        boolean any = false;
        for (Weapon weapon : plugin.weapons().all()) {
            long total = experience(target.getUniqueId(), weapon.id());
            int level = level(target.getUniqueId(), weapon.id());
            if (total == 0 && !plugin.getConfig().getBoolean("mastery.show-untrained", true)) {
                continue;
            }
            any = true;
            long into = experienceIntoLevel(target.getUniqueId(), weapon.id());
            long needed = experienceForNextLevel(target.getUniqueId(), weapon.id());
            String progress = needed == 0 ? "MAX" : into + "/" + needed + " XP";
            viewer.sendMessage(Text.color("&7" + weapon.displayName() + " &8» &bLv." + level + " &8(" + progress + ")"));
        }
        if (!any) {
            viewer.sendMessage(Text.color("&7No mastery progress yet."));
        }
        viewer.sendMessage(Text.color("&8&m--------------------------------------"));
    }

    private void load() {
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("players");
        if (root == null) {
            return;
        }
        for (String rawUuid : root.getKeys(false)) {
            UUID uuid;
            try {
                uuid = UUID.fromString(rawUuid);
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Skipping invalid UUID in mastery data: " + rawUuid);
                continue;
            }
            ConfigurationSection weapons = root.getConfigurationSection(rawUuid);
            if (weapons == null) {
                continue;
            }
            Map<String, Long> values = new HashMap<>();
            for (String weapon : weapons.getKeys(false)) {
                values.put(weapon.toLowerCase(), Math.max(0L, weapons.getLong(weapon, 0L)));
            }
            if (!values.isEmpty()) {
                experience.put(uuid, values);
            }
        }
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Map<String, Long>> player : experience.entrySet()) {
            for (Map.Entry<String, Long> weapon : player.getValue().entrySet()) {
                yaml.set("players." + player.getKey() + "." + weapon.getKey(), weapon.getValue());
            }
        }
        File parent = file.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning("Could not create data folder for weapon mastery.");
            return;
        }
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save weapon mastery: " + e.getMessage());
        }
    }
}
