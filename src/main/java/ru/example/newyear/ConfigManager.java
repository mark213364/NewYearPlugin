package ru.example.newyear;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
     * Adds only missing keys from the bundled defaults. Existing YAML text,
     * comments, ordering and values are retained; additions are inserted at
     * the end of their existing parent section (or at EOF for a new section).
     */
    public void reload() {
        syncYamlFile("config.yml");
        plugin.reloadConfig();
        config = plugin.getConfig();

        syncYamlFile("settings.yml");
        syncYamlFile("enchantments.yml");
        syncYamlFile("potions.yml");

        settings = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "settings.yml"));
        enchantments = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "enchantments.yml"));
        potions = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "potions.yml"));

        // Legacy snow-fight settings from older config.yml versions remain supported.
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

    private void syncYamlFile(String name) {
        File file = new File(plugin.getDataFolder(), name);
        if (!file.exists()) {
            plugin.saveResource(name, false);
            return;
        }

        try (InputStream in = plugin.getResource(name)) {
            if (in == null) return;
            FileConfiguration defaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
            FileConfiguration current = YamlConfiguration.loadConfiguration(file);
            List<String> lines = new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
            boolean changed = appendMissing(lines, current, defaults, "", 0);
            if (changed) {
                Files.writeString(file.toPath(), String.join(System.lineSeparator(), lines)
                        + System.lineSeparator(), StandardCharsets.UTF_8);
                plugin.getLogger().info("В " + name + " добавлены отсутствующие параметры. Существующие настройки сохранены.");
            }
        } catch (Exception ex) {
            plugin.getLogger().severe("Не удалось проверить/обновить " + name + ": " + ex.getMessage());
        }
    }

    private boolean appendMissing(List<String> lines, ConfigurationSection current,
                                  ConfigurationSection defaults, String parentPath, int indent) {
        boolean changed = false;
        for (String key : defaults.getKeys(false)) {
            String path = parentPath.isEmpty() ? key : parentPath + "." + key;
            if (defaults.isConfigurationSection(key)) {
                ConfigurationSection currentChild = current.getConfigurationSection(key);
                ConfigurationSection defaultChild = defaults.getConfigurationSection(key);
                if (currentChild == null) {
                    insertSnippet(lines, parentPath, indent, key, toMap(defaultChild));
                    current.set(key, toMap(defaultChild));
                    changed = true;
                } else {
                    changed |= appendMissing(lines, currentChild, defaultChild, path, indent + 2);
                }
            } else if (!current.contains(key)) {
                insertSnippet(lines, parentPath, indent, key, defaults.get(key));
                current.set(key, defaults.get(key));
                changed = true;
            }
        }
        return changed;
    }

    private Map<String, Object> toMap(ConfigurationSection section) {
        Map<String, Object> values = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            if (section.isConfigurationSection(key)) {
                values.put(key, toMap(section.getConfigurationSection(key)));
            } else {
                values.put(key, section.get(key));
            }
        }
        return values;
    }

    private void insertSnippet(List<String> lines, String parentPath, int indent, String key, Object value) {
        YamlConfiguration fragment = new YamlConfiguration();
        fragment.set(key, value);
        String prefix = " ".repeat(Math.max(0, indent));
        List<String> snippet = fragment.saveToString().lines()
                .filter(line -> !line.isBlank())
                .map(line -> prefix + line)
                .toList();
        int insertion = findSectionEnd(lines, parentPath);
        lines.addAll(insertion, snippet);
    }

    private int findSectionEnd(List<String> lines, String parentPath) {
        if (parentPath == null || parentPath.isEmpty()) return lines.size();
        String[] parts = parentPath.split("\\.");
        int searchFrom = 0;
        int sectionEnd = lines.size();
        int header = -1;
        for (int depth = 0; depth < parts.length; depth++) {
            int expectedIndent = depth * 2;
            header = -1;
            for (int i = searchFrom; i < sectionEnd; i++) {
                String line = lines.get(i);
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                int lineIndent = line.length() - line.stripLeading().length();
                String trimmed = line.trim();
                String target = parts[depth] + ":";
                if (lineIndent == expectedIndent
                        && (trimmed.equals(target) || trimmed.startsWith(target + " "))) {
                    header = i;
                    break;
                }
            }
            if (header < 0) return lines.size();
            int end = lines.size();
            for (int i = header + 1; i < sectionEnd; i++) {
                String line = lines.get(i);
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                int lineIndent = line.length() - line.stripLeading().length();
                if (lineIndent <= expectedIndent) {
                    end = i;
                    break;
                }
            }
            sectionEnd = end;
            searchFrom = header + 1;
        }
        return sectionEnd;
    }

    public FileConfiguration getEnchantments() { return enchantments; }
    public FileConfiguration getPotions() { return potions; }
    public FileConfiguration getConfig() { return config; }
    public FileConfiguration getSettings() { return settings; }
}
