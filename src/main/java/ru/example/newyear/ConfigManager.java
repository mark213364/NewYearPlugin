package ru.example.newyear;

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
        settings = YamlConfiguration.loadConfiguration(settingsFile);
        try (InputStream in = plugin.getResource("settings.yml")) {
            if (in != null) {
                settings.setDefaults(YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8)));
                settings.options().copyDefaults(true);
                settings.save(settingsFile);
            }
        } catch (Exception ex) {
            plugin.getLogger().warning("Не удалось загрузить значения settings.yml по умолчанию: " + ex.getMessage());
        }
    }

    public FileConfiguration getConfig() { return config; }
    public FileConfiguration getSettings() { return settings; }
}
