package dev.buildwithbanerjee.arsenal.weapon;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import dev.buildwithbanerjee.arsenal.util.Text;
import dev.buildwithbanerjee.arsenal.util.TimeUtil;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads weapons from weapons.yml, builds their items and runs their abilities with cooldowns.
 */
public class WeaponManager {

    public enum Click { LEFT, RIGHT }

    private final ArsenalPlugin plugin;
    private final YamlFile file;
    private final NamespacedKey weaponKey;
    private final Map<String, Weapon> weapons = new LinkedHashMap<>();
    private final WeaponAbilities abilities;

    public WeaponManager(ArsenalPlugin plugin, YamlFile file) {
        this.plugin = plugin;
        this.file = file;
        this.weaponKey = new NamespacedKey(plugin, "weapon");
        this.abilities = new WeaponAbilities(plugin);
        load();
    }

    public void load() {
        weapons.clear();
        ConfigurationSection root = file.get().getConfigurationSection("weapons");
        if (root == null) {
            plugin.getLogger().warning("weapons.yml has no 'weapons:' section");
            return;
        }
        for (String id : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(id);
            if (section == null || !section.getBoolean("enabled", true)) {
                continue;
            }
            WeaponType type = WeaponType.parse(section.getString("type"));
            if (type == null) {
                plugin.getLogger().warning("Weapon '" + id + "' has an unknown type: " + section.getString("type"));
                continue;
            }
            weapons.put(id.toLowerCase(), new Weapon(id.toLowerCase(), type, section));
        }
        plugin.getLogger().info("Loaded " + weapons.size() + " custom weapons.");
    }

    public Collection<Weapon> all() {
        return weapons.values();
    }

    public Weapon get(String id) {
        return id == null ? null : weapons.get(id.toLowerCase());
    }

    public WeaponAbilities abilities() {
        return abilities;
    }

    public ItemStack createItem(Weapon weapon, int amount) {
        ConfigurationSection s = weapon.section();
        Material material = Material.matchMaterial(s.getString("material", "DIAMOND_SWORD"));
        if (material == null || !material.isItem()) {
            material = Material.DIAMOND_SWORD;
        }
        ItemStack item = new ItemStack(material, Math.max(1, amount));
        ItemMeta meta = item.getItemMeta();
        if (meta == null) {
            return item;
        }
        meta.setDisplayName(Text.color(weapon.displayName()));
        List<String> lore = new ArrayList<>();
        for (String line : s.getStringList("lore")) {
            lore.add(Text.color(line
                    .replace("%left_name%", weapon.leftName())
                    .replace("%right_name%", weapon.rightName())
                    .replace("%left_cooldown%", TimeUtil.format(weapon.leftCooldownMillis()))
                    .replace("%right_cooldown%", TimeUtil.format(weapon.rightCooldownMillis()))));
        }
        meta.setLore(lore);
        int model = s.getInt("custom-model-data", 0);
        if (model > 0) {
            meta.setCustomModelData(model);
        }
        if (s.getBoolean("unbreakable", true)) {
            meta.setUnbreakable(true);
            meta.addItemFlags(ItemFlag.HIDE_UNBREAKABLE);
        }
        if (s.getBoolean("glow", true)) {
            meta.setEnchantmentGlintOverride(true);
        }
        meta.getPersistentDataContainer().set(weaponKey, PersistentDataType.STRING, weapon.id());
        item.setItemMeta(meta);
        return item;
    }

    public Weapon fromItem(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(weaponKey, PersistentDataType.STRING);
        return get(id);
    }

    public boolean isWorldDisabled(Player player) {
        return plugin.getConfig().getStringList("weapons.disabled-worlds").contains(player.getWorld().getName());
    }

    public long remaining(Player player, Weapon weapon, Click click) {
        boolean global = click == Click.LEFT ? weapon.leftGlobal() : weapon.rightGlobal();
        return plugin.cooldowns().remaining(player.getUniqueId(), key(weapon, click), global);
    }

    private String key(Weapon weapon, Click click) {
        return weapon.id() + "." + (click == Click.LEFT ? "left" : "right");
    }

    /**
     * Runs an ability if the player may use it and it is off cooldown.
     *
     * @return true if the ability fired
     */
    public boolean use(Player player, Weapon weapon, Click click) {
        if (isWorldDisabled(player)) {
            plugin.messages().actionBar(player, "weapon.disabled-world");
            return false;
        }
        if (!player.hasPermission("arsenal.use") || !player.hasPermission("arsenal.weapon." + weapon.id())) {
            plugin.messages().actionBar(player, "weapon.no-permission");
            return false;
        }
        boolean global = click == Click.LEFT ? weapon.leftGlobal() : weapon.rightGlobal();
        String abilityName = click == Click.LEFT ? weapon.leftName() : weapon.rightName();
        long left = plugin.cooldowns().remaining(player.getUniqueId(), key(weapon, click), global);
        if (left > 0 && !player.hasPermission("arsenal.bypass.cooldown")) {
            plugin.messages().actionBar(player, global ? "weapon.cooldown-global" : "weapon.cooldown",
                    "ability", abilityName, "time", TimeUtil.format(left));
            return false;
        }
        long base = click == Click.LEFT ? weapon.leftCooldownMillis() : weapon.rightCooldownMillis();
        long cooldown = (long) (base * plugin.events().cooldownMultiplier());
        // Set the cooldown first so a failing or recursive ability can never be spammed.
        plugin.cooldowns().set(player.getUniqueId(), key(weapon, click), cooldown, global);

        boolean fired;
        try {
            fired = click == Click.LEFT ? abilities.left(player, weapon) : abilities.right(player, weapon);
        } catch (RuntimeException e) {
            plugin.getLogger().warning("Ability " + weapon.id() + " " + click + " failed: " + e.getMessage());
            fired = false;
        }
        if (!fired) {
            // Nothing happened (for example no target in range) so give the cooldown back.
            plugin.cooldowns().set(player.getUniqueId(), key(weapon, click), 1, global);
            return false;
        }
        plugin.messages().actionBar(player, "weapon.used", "ability", abilityName,
                "time", TimeUtil.format(cooldown));
        return true;
    }
}
