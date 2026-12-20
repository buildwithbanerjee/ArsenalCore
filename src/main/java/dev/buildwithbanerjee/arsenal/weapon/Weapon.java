package dev.buildwithbanerjee.arsenal.weapon;

import org.bukkit.configuration.ConfigurationSection;

/**
 * One weapon loaded from weapons.yml.
 */
public record Weapon(String id, WeaponType type, ConfigurationSection section) {

    public ConfigurationSection left() {
        ConfigurationSection s = section.getConfigurationSection("left-click");
        return s != null ? s : section.createSection("left-click");
    }

    public ConfigurationSection right() {
        ConfigurationSection s = section.getConfigurationSection("right-click");
        return s != null ? s : section.createSection("right-click");
    }

    public String displayName() {
        return section.getString("name", id);
    }

    public String leftName() {
        return left().getString("name", "Primary");
    }

    public String rightName() {
        return right().getString("name", "Ultimate");
    }

    public long leftCooldownMillis() {
        return (long) (left().getDouble("cooldown", 5) * 1000L);
    }

    public long rightCooldownMillis() {
        return (long) (right().getDouble("cooldown", 1800) * 1000L);
    }

    public boolean leftGlobal() {
        return left().getBoolean("global-cooldown", false);
    }

    public boolean rightGlobal() {
        return right().getBoolean("global-cooldown", false);
    }
}
