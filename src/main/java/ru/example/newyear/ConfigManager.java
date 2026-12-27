package ru.example.newyear;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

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

    public void reload() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        config = plugin.getConfig();

        File settingsFile = new File(plugin.getDataFolder(), "settings.yml");
        if (!settingsFile.exists()) {
            plugin.saveResource("settings.yml", false);
        }

        // Read the server's file as-is. Bundled values are fallback values only:
        // never copy defaults into or save over an existing user-edited settings.yml.
        settings = YamlConfiguration.loadConfiguration(settingsFile);
        enchantments = loadSeparateConfig("enchantments.yml");
        potions = loadSeparateConfig("potions.yml");
        try (InputStream in = plugin.getResource("settings.yml")) {
            if (in != null) {
                FileConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                settings.setDefaults(defaults);
                mergeMissing(settings, defaults);
                // Keep values from older releases that stored snow-fight settings in config.yml.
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
        } catch (Exception ex) {
            plugin.getLogger().warning("Не удалось загрузить значения settings.yml по умолчанию: " + ex.getMessage());
        }
    }

    private FileConfiguration loadSeparateConfig(String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.exists()) plugin.saveResource(name, false);
        FileConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        // Keep existing server edits, but expose newly added bundled defaults on upgrades.
        try (InputStream in = plugin.getResource(name)) {
            if (in != null) {
                FileConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                loaded.setDefaults(defaults);
                mergeMissing(loaded, defaults);
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("Не удалось загрузить значения " + name + " по умолчанию: " + ex.getMessage());
        }
        return loaded;
    }

    private void mergeMissing(ConfigurationSection target, ConfigurationSection defaults) {
        for (String key : defaults.getKeys(false)) {
            String path = key;
            if (defaults.isConfigurationSection(path)) {
                if (!target.isConfigurationSection(path)) {
                    if (!target.contains(path)) target.createSection(path);
                }
                ConfigurationSection targetSection = target.getConfigurationSection(path);
                ConfigurationSection defaultSection = defaults.getConfigurationSection(path);
                if (targetSection != null && defaultSection != null) {
                    mergeMissing(targetSection, defaultSection);
                }
            } else if (!target.contains(path)) {
                target.set(path, defaults.get(path));
            }
        }
    }

    public FileConfiguration getEnchantments() { return enchantments; }
    public FileConfiguration getPotions() { return potions; }
    public FileConfiguration getConfig() { return config; }
    public FileConfiguration getSettings() { return settings; }
}
