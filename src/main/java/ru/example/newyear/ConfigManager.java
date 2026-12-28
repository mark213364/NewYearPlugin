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
    private FileConfiguration enchantments;
    private FileConfiguration potions;

    public ConfigManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    /**
     * Reloads existing configuration files only.
     * Missing bundled configuration files are copied once; existing user files are never overwritten.
     */
    public void reload() {
        plugin.reloadConfig();
        config = plugin.getConfig();

        saveBundledConfigIfMissing("settings.yml");
        saveBundledConfigIfMissing("enchantments.yml");
        saveBundledConfigIfMissing("potions.yml");
        settings = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "settings.yml"));
        mergeWinterLootDefaults();
        enchantments = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "enchantments.yml"));
        mergeMissingDefaults(enchantments, "enchantments.yml");
        potions = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "potions.yml"));
        mergeMissingDefaults(potions, "potions.yml");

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

    private void saveBundledConfigIfMissing(String name) {
        File target = new File(plugin.getDataFolder(), name);
        if (!target.exists()) plugin.saveResource(name, false);
    }

    private void mergeMissingDefaults(FileConfiguration target, String resourceName) {
        File targetFile = new File(plugin.getDataFolder(), resourceName);
        boolean changed = false;
        try (InputStream stream = plugin.getResource(resourceName)) {
            if (stream == null) return;
            FileConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            for (String path : defaults.getKeys(true)) {
                if (defaults.getConfigurationSection(path) == null && !target.contains(path)) {
                    target.set(path, defaults.get(path));
                    changed = true;
                }
            }
            if (changed) target.save(targetFile);
        } catch (java.io.IOException ex) {
            plugin.getLogger().warning("Не удалось обновить " + resourceName + " настройками по умолчанию: " + ex.getMessage());
        }
    }

    private void mergeWinterLootDefaults() {
        try (InputStream stream = plugin.getResource("settings.yml")) {
            if (stream == null) return;
            FileConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(stream, StandardCharsets.UTF_8));
            String[] paths = {
                    "treasure-hunt.loot.winter_ice_trap",
                    "treasure-hunt.loot.winter_north_wind",
                    "treasure-hunt.loot.winter_snow_wall",
                    "grinch.drops.rare.items.ice_trap",
                    "grinch.drops.uncommon.items.north_wind",
                    "grinch.drops.rare.items.snow_wall",
                    "grinch.drops.epic.items.ice_trap",
                    "grinch.drops.epic.items.north_wind",
                    "grinch.drops.epic.items.snow_wall"
            };
            for (String path : paths) {
                var section = defaults.getConfigurationSection(path);
                if (section == null) continue;
                for (String key : section.getKeys(true)) {
                    String fullPath = path + "." + key;
                    if (defaults.getConfigurationSection(fullPath) == null && !settings.contains(fullPath)) {
                        settings.set(fullPath, defaults.get(fullPath));
                    }
                }
            }
            mergeArtifactLootDefaults(defaults);
            // Ice Trap must never remain in the common Grinch pool on upgraded servers.
            settings.set("grinch.drops.common.items.ice_trap", null);
        } catch (java.io.IOException ex) {
            plugin.getLogger().warning("Не удалось загрузить встроенные настройки зимних расходников: " + ex.getMessage());
        }
    }

    private void mergeArtifactLootDefaults(FileConfiguration defaults) {
        var loot = defaults.getConfigurationSection("treasure-hunt.loot");
        if (loot == null) return;
        for (String key : loot.getKeys(false)) {
            if (!(key.startsWith("sphere_") || key.startsWith("talisman_"))
                    || !(key.endsWith("_epic") || key.endsWith("_legendary"))) continue;
            String path = "treasure-hunt.loot." + key;
            var section = defaults.getConfigurationSection(path);
            if (section == null) continue;
            for (String child : section.getKeys(true)) {
                String fullPath = path + "." + child;
                if (defaults.getConfigurationSection(fullPath) == null && !settings.contains(fullPath)) {
                    settings.set(fullPath, defaults.get(fullPath));
                }
            }
            String legacyKey = key.substring(0, key.lastIndexOf('_'));
            settings.set("treasure-hunt.loot." + legacyKey, null);
        }
    }

    public FileConfiguration getEnchantments() { return enchantments; }
    public FileConfiguration getPotions() { return potions; }
    public FileConfiguration getConfig() { return config; }
    public FileConfiguration getSettings() { return settings; }
}
