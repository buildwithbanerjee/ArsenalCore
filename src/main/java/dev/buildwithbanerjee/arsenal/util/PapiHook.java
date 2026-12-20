package dev.buildwithbanerjee.arsenal.util;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.Method;

/**
 * Optional PlaceholderAPI support without a hard dependency. If PlaceholderAPI is installed, any
 * %placeholder% from other plugins (Vault balance, LuckPerms rank, ...) works in the scoreboard and announcements.
 */
public final class PapiHook {

    private static Method setPlaceholders;
    private static boolean checked;

    private PapiHook() {
    }

    public static boolean isEnabled() {
        init();
        return setPlaceholders != null;
    }

    private static void init() {
        if (checked) {
            return;
        }
        checked = true;
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        try {
            Class<?> api = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            setPlaceholders = api.getMethod("setPlaceholders", org.bukkit.OfflinePlayer.class, String.class);
        } catch (ReflectiveOperationException e) {
            setPlaceholders = null;
        }
    }

    public static String apply(Player player, String text) {
        init();
        if (setPlaceholders == null || text == null || text.indexOf('%') < 0) {
            return text;
        }
        try {
            return (String) setPlaceholders.invoke(null, player, text);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return text;
        }
    }
}
