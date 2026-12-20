package dev.buildwithbanerjee.arsenal.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;

/**
 * A small wrapper around one .yml file in the plugin folder. The bundled copy is written on first start,
 * and missing keys are filled in from the bundled defaults so old configs keep working after updates.
 */
public class YamlFile {

    private final JavaPlugin plugin;
    private final String name;
    private final File file;
    private FileConfiguration config;

    public YamlFile(JavaPlugin plugin, String name) {
        this.plugin = plugin;
        this.name = name;
        this.file = new File(plugin.getDataFolder(), name);
        reload();
    }

    public void reload() {
        if (!file.exists()) {
            plugin.saveResource(name, false);
        }
        config = YamlConfiguration.loadConfiguration(file);
        InputStream defaults = plugin.getResource(name);
        if (defaults != null) {
            YamlConfiguration defConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaults, StandardCharsets.UTF_8));
            config.setDefaults(defConfig);
        }
    }

    public void save() {
        try {
            config.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save " + name, e);
        }
    }

    public FileConfiguration get() {
        return config;
    }

    public File getFile() {
        return file;
    }

    public String getName() {
        return name;
    }
}
