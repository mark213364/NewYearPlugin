package ru.example.newyear;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ConfigManager {
    private final NewYearPlugin plugin;
    private FileConfiguration config;
    private FileConfiguration settings;
    private FileConfiguration enchantments;
    private FileConfiguration potions;

    private static final Map<String, List<String>> SETTINGS_FILES = new LinkedHashMap<>();
    static {
        SETTINGS_FILES.put("mob-drops.yml", List.of("mob-drops"));
        SETTINGS_FILES.put("events.yml", List.of("snow-fight", "winter", "treasure-hunt", "winter-trader"));
        SETTINGS_FILES.put("gifts.yml", List.of("exchange-gui", "roulette", "golden-roulette"));
        SETTINGS_FILES.put("bosses.yml", List.of("grinch", "holiday-bosses"));
        SETTINGS_FILES.put("progression.yml", List.of("artifacts", "progress"));
        SETTINGS_FILES.put("items.yml", List.of("custom-enchantments", "potion-stacking"));
    }

    public ConfigManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    /**
     * Loads split settings files into one in-memory configuration. Existing settings.yml
     * installations are migrated section-by-section on the first startup.
     */
    public void reload() {
        plugin.reloadConfig();
        config = plugin.getConfig();

        File legacyFile = new File(plugin.getDataFolder(), "settings.yml");
        FileConfiguration legacy = legacyFile.exists()
                ? YamlConfiguration.loadConfiguration(legacyFile) : new YamlConfiguration();
        settings = new YamlConfiguration();

        for (Map.Entry<String, List<String>> entry : SETTINGS_FILES.entrySet()) {
            String fileName = entry.getKey();
            File targetFile = new File(plugin.getDataFolder(), fileName);
            if (!targetFile.exists()) {
                if (legacyFile.exists()) {
                    FileConfiguration migrated = new YamlConfiguration();
                    for (String section : entry.getValue()) {
                        if (legacy.isSet(section)) copySection(legacy, migrated, section);
                    }
                    try {
                        if (!targetFile.getParentFile().exists()) targetFile.getParentFile().mkdirs();
                        migrated.save(targetFile);
                    } catch (java.io.IOException ex) {
                        plugin.getLogger().severe("Не удалось перенести настройки в " + fileName + ": " + ex.getMessage());
                    }
                } else {
                    saveBundledConfigIfMissing(fileName);
                }
            }

            FileConfiguration split = YamlConfiguration.loadConfiguration(targetFile);
            mergeMissingDefaults(split, fileName);
            for (String section : entry.getValue()) {
                if (split.isSet(section)) copySection(split, settings, section);
            }
        }

        // Compatibility with old snow-fight values stored in config.yml.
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

        mergeWinterLootDefaults();
        enchantments = loadBundledConfig("enchantments.yml");
        mergeMissingDefaults(enchantments, "enchantments.yml");
        potions = loadBundledConfig("potions.yml");
        mergeMissingDefaults(potions, "potions.yml");
    }

    private void copySection(FileConfiguration source, FileConfiguration target, String root) {
        ConfigurationSection section = source.getConfigurationSection(root);
        if (section == null) {
            if (source.isSet(root)) target.set(root, source.get(root));
            return;
        }
        for (String path : section.getKeys(true)) {
            String fullPath = root + "." + path;
            if (source.getConfigurationSection(fullPath) == null) {
                target.set(fullPath, source.get(fullPath));
            }
        }
    }

    private FileConfiguration loadBundledConfig(String name) {
        saveBundledConfigIfMissing(name);
        return YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), name));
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
                ConfigurationSection section = defaults.getConfigurationSection(path);
                if (section == null) continue;
                for (String key : section.getKeys(true)) {
                    String fullPath = path + "." + key;
                    if (defaults.getConfigurationSection(fullPath) == null && !settings.contains(fullPath)) {
                        settings.set(fullPath, defaults.get(fullPath));
                    }
                }
            }
            mergeArtifactLootDefaults(defaults);
            settings.set("grinch.drops.common.items.ice_trap", null);
        } catch (java.io.IOException ex) {
            plugin.getLogger().warning("Не удалось загрузить встроенные настройки зимних расходников: " + ex.getMessage());
        }
    }

    private void mergeArtifactLootDefaults(FileConfiguration defaults) {
        ConfigurationSection loot = defaults.getConfigurationSection("treasure-hunt.loot");
        if (loot == null) return;
        for (String key : loot.getKeys(false)) {
            if (!(key.startsWith("sphere_") || key.startsWith("talisman_"))
                    || !(key.endsWith("_epic") || key.endsWith("_legendary"))) continue;
            String path = "treasure-hunt.loot." + key;
            ConfigurationSection section = defaults.getConfigurationSection(path);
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
