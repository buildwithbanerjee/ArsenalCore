package dev.buildwithbanerjee.arsenal.reward;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.util.TimeUtil;
import dev.buildwithbanerjee.arsenal.weapon.Weapon;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reward packs from rewards.yml: commands, items and custom weapons. Also handles /daily and first-join rewards.
 */
public class RewardManager {

    private final ArsenalPlugin plugin;
    private final YamlFile file;
    private final File dataFile;
    private final YamlConfiguration data;

    public RewardManager(ArsenalPlugin plugin, YamlFile file) {
        this.plugin = plugin;
        this.file = file;
        this.dataFile = new File(plugin.getDataFolder(), "data/rewards-data.yml");
        this.data = YamlConfiguration.loadConfiguration(dataFile);
    }

    public List<String> ids() {
        ConfigurationSection s = file.get().getConfigurationSection("rewards");
        return s == null ? new ArrayList<>() : new ArrayList<>(s.getKeys(false));
    }

    public boolean exists(String id) {
        return file.get().isConfigurationSection("rewards." + id);
    }

    /** Gives a reward pack. Items that do not fit are dropped at the player's feet. */
    public boolean give(Player player, String id) {
        ConfigurationSection r = file.get().getConfigurationSection("rewards." + id);
        if (r == null) {
            return false;
        }
        Map<String, String> ph = Map.of("player", player.getName(), "uuid", player.getUniqueId().toString(),
                "reward", Text.color(r.getString("display-name", id)));
        for (String cmd : r.getStringList("commands")) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), Text.replace(cmd, ph));
        }
        for (String entry : r.getStringList("items")) {
            String[] parts = entry.split(":");
            Material material = Material.matchMaterial(parts[0]);
            if (material == null || !material.isItem()) {
                plugin.getLogger().warning("Reward '" + id + "' has an unknown item: " + entry);
                continue;
            }
            int amount = 1;
            if (parts.length > 1) {
                try {
                    amount = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ignored) {
                    // keep 1
                }
            }
            giveItem(player, new ItemStack(material, Math.max(1, amount)));
        }
        for (String weaponId : r.getStringList("weapons")) {
            Weapon weapon = plugin.weapons().get(weaponId);
            if (weapon != null) {
                giveItem(player, plugin.weapons().createItem(weapon, 1));
            }
        }
        for (String line : r.getStringList("message")) {
            player.sendMessage(Text.color(Text.replace(line, ph)));
        }
        String broadcast = r.getString("broadcast", "");
        if (!broadcast.isEmpty()) {
            Bukkit.broadcastMessage(Text.color(Text.replace(broadcast, ph)));
        }
        return true;
    }

    private void giveItem(Player player, ItemStack item) {
        for (ItemStack left : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
    }

    public void giveFirstJoin(Player player) {
        String id = file.get().getString("first-join.reward", "");
        if (file.get().getBoolean("first-join.enabled", true) && !id.isEmpty()) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (player.isOnline()) {
                    give(player, id);
                }
            }, 40L);
        }
    }

    public long dailyRemaining(Player player) {
        long last = data.getLong("daily." + player.getUniqueId(), 0);
        long cooldown = (long) (file.get().getDouble("daily.cooldown-hours", 24) * 3_600_000L);
        return Math.max(0, last + cooldown - System.currentTimeMillis());
    }

    public void claimDaily(Player player) {
        if (!file.get().getBoolean("daily.enabled", true)) {
            plugin.messages().send(player, "rewards.daily-disabled");
            return;
        }
        long left = dailyRemaining(player);
        if (left > 0) {
            plugin.messages().send(player, "rewards.daily-wait", "time", TimeUtil.format(left));
            return;
        }
        String id = file.get().getString("daily.reward", "daily");
        if (!give(player, id)) {
            plugin.messages().send(player, "rewards.unknown", "reward", id);
            return;
        }
        data.set("daily." + player.getUniqueId(), System.currentTimeMillis());
        save();
        plugin.messages().send(player, "rewards.daily-claimed");
    }

    public void save() {
        File parent = dataFile.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            return;
        }
        try {
            data.save(dataFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save reward data: " + e.getMessage());
        }
    }
}
