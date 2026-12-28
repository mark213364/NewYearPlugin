package ru.example.newyear;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;

public class ConfigManager {
    private final NewYearPlugin plugin;
    private FileConfiguration config;
    private FileConfiguration settings;
    private FileConfiguration enchantments;
    private FileConfiguration potions;

    public ConfigManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    /**
     * Reloads existing configuration files only.
     * This method deliberately never creates files or inserts missing YAML keys.
     */
    public void reload() {
        plugin.reloadConfig();
        config = plugin.getConfig();

        settings = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "settings.yml"));
        enchantments = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "enchantments.yml"));
        potions = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "potions.yml"));

        // Legacy snow-fight settings from older config.yml versions remain supported in memory only.
        String[] legacyPaths = {
                "snow-fight.enabled", "snow-fight.world", "snow-fight.interval-minutes",
                "snow-fight.warn-minutes", "snow-fight.duration-minutes",
                "snow-fight.return-delay-seconds", "snow-fight.knockback.horizontal",
                "snow-fight.knockback.vertical", "snow-fight.spawn.x", "snow-fight.spawn.y",
                "snow-fight.spawn.z", "snow-fight.spawn.yaw", "snow-fight.spawn.pitch"
        };
        for (String path : legacyPaths) {
            if (!settings.isSet(path) && config.isSet(path)) settings.set(path, config.get(path));
        }
    }

    public FileConfiguration getEnchantments() { return enchantments; }
    public FileConfiguration getPotions() { return potions; }
    public FileConfiguration getConfig() { return config; }
    public FileConfiguration getSettings() { return settings; }
}
