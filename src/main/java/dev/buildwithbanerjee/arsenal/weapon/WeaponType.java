package dev.buildwithbanerjee.arsenal.weapon;

import java.util.Locale;

/**
 * The seven built-in ability sets. A weapon in weapons.yml picks one with "type:", so the server owner
 * can rename weapons, change materials and tune numbers without touching code.
 */
public enum WeaponType {
    LIGHTNING,
    INFERNO,
    FROST,
    SHADOW,
    VENOM,
    EARTH,
    ECLIPSE;

    public static WeaponType parse(String value) {
        if (value == null) {
            return null;
        }
        try {
            return valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
