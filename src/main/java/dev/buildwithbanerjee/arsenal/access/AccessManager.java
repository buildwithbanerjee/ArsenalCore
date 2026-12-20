package dev.buildwithbanerjee.arsenal.access;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import dev.buildwithbanerjee.arsenal.config.YamlFile;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Controls who may use admin commands, based on accounts.yml.
 *
 * The server console is always trusted. On a Pterodactyl (or any) panel, the console tab and the File Manager
 * are only available to people with panel access, so only they can run console-only commands or edit accounts.yml.
 * Being OP in game is NOT enough unless op-bypass is turned on.
 */
public class AccessManager {

    private final ArsenalPlugin plugin;
    private final YamlFile file;

    public AccessManager(ArsenalPlugin plugin, YamlFile file) {
        this.plugin = plugin;
        this.file = file;
    }

    public static boolean isConsole(CommandSender sender) {
        return sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender;
    }

    /**
     * @param group command group, for example "give", "event", "reward", "reload", "account"
     */
    public boolean canUse(CommandSender sender, String group) {
        if (isConsole(sender)) {
            return true;
        }
        if (isConsoleOnly(group)) {
            return false;
        }
        if (!(sender instanceof Player player)) {
            return false;
        }
        ConfigurationSection settings = file.get().getConfigurationSection("settings");
        boolean requireListed = settings == null || settings.getBoolean("require-listed-account", true);
        boolean opBypass = settings != null && settings.getBoolean("op-bypass", false);

        if (opBypass && player.isOp()) {
            return true;
        }
        if (!requireListed) {
            return player.hasPermission("arsenal.admin") || player.hasPermission("arsenal.admin." + group);
        }
        ConfigurationSection account = findAccount(player);
        if (account == null) {
            return false;
        }
        List<String> allowed = account.getStringList("allowed");
        if (allowed.isEmpty()) {
            String role = account.getString("role", "ADMIN").toUpperCase(Locale.ROOT);
            allowed = file.get().getStringList("roles." + role);
        }
        for (String entry : allowed) {
            if (entry.equals("*") || entry.equalsIgnoreCase(group)) {
                return true;
            }
        }
        return false;
    }

    public boolean isConsoleOnly(String group) {
        for (String entry : file.get().getStringList("settings.console-only")) {
            if (entry.equalsIgnoreCase(group)) {
                return true;
            }
        }
        return false;
    }

    private ConfigurationSection findAccount(Player player) {
        ConfigurationSection accounts = file.get().getConfigurationSection("accounts");
        if (accounts == null) {
            return null;
        }
        boolean allowNameMatch = file.get().getBoolean("settings.allow-name-match", false);
        for (String key : accounts.getKeys(false)) {
            ConfigurationSection section = accounts.getConfigurationSection(key);
            if (section == null || !section.getBoolean("enabled", true)) {
                continue;
            }
            String uuid = section.getString("uuid", "");
            if (!uuid.isEmpty() && uuid.equalsIgnoreCase(player.getUniqueId().toString())) {
                return section;
            }
            if (allowNameMatch && player.getName().equalsIgnoreCase(section.getString("name", key))) {
                return section;
            }
        }
        return null;
    }

    public List<String> describeAccounts() {
        List<String> out = new ArrayList<>();
        ConfigurationSection accounts = file.get().getConfigurationSection("accounts");
        if (accounts == null) {
            return out;
        }
        for (String key : accounts.getKeys(false)) {
            ConfigurationSection s = accounts.getConfigurationSection(key);
            if (s == null) {
                continue;
            }
            out.add(key + " | name=" + s.getString("name", key) + " | role=" + s.getString("role", "ADMIN")
                    + " | uuid=" + s.getString("uuid", "-") + " | enabled=" + s.getBoolean("enabled", true));
        }
        return out;
    }

    /** Console only: add or update an account. */
    public void addAccount(String name, String uuid, String role) {
        String path = "accounts." + name;
        file.get().set(path + ".name", name);
        file.get().set(path + ".uuid", uuid);
        file.get().set(path + ".role", role.toUpperCase(Locale.ROOT));
        file.get().set(path + ".enabled", true);
        file.save();
    }

    /** Console only: remove an account. */
    public boolean removeAccount(String name) {
        ConfigurationSection accounts = file.get().getConfigurationSection("accounts");
        if (accounts == null) {
            return false;
        }
        for (String key : accounts.getKeys(false)) {
            if (key.equalsIgnoreCase(name)) {
                file.get().set("accounts." + key, null);
                file.save();
                return true;
            }
        }
        return false;
    }

    public void log(CommandSender sender, String action) {
        if (!file.get().getBoolean("settings.log-admin-actions", true)) {
            return;
        }
        File logFile = new File(plugin.getDataFolder(), "logs/admin-actions.log");
        File parent = logFile.getParentFile();
        if (!parent.exists() && !parent.mkdirs()) {
            return;
        }
        String line = "[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "] "
                + sender.getName() + ": " + action;
        try (PrintWriter writer = new PrintWriter(new FileWriter(logFile, true))) {
            writer.println(line);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not write admin log: " + e.getMessage());
        }
    }
}
