package ru.example.newyear;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import ru.example.newyear.util.ItemStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PotionManager {
    private final NewYearPlugin plugin;
    private final NamespacedKey potionKey;

    public PotionManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.potionKey = new NamespacedKey(plugin, "custom_potion");
    }

    public List<String> getEnabledIds() {
        if (!plugin.getPotionsConfig().getBoolean("enabled", true)) return List.of();
        ConfigurationSection section = plugin.getPotionsConfig().getConfigurationSection("custom-potions");
        if (section == null) return List.of();
        List<String> ids = new ArrayList<>();
        for (String id : section.getKeys(false)) {
            if (plugin.getPotionsConfig().getBoolean("custom-potions." + id + ".enabled", true)) ids.add(id);
        }
        return ids;
    }

    public ItemStack createPotion(String id) {
        String path = "custom-potions." + id;
        var config = plugin.getPotionsConfig();
        if (!config.getBoolean("enabled", true) || !config.getBoolean(path + ".enabled", true)) return null;
        Material material = Material.matchMaterial(config.getString(path + ".material", "POTION"));
        if (material != Material.POTION && material != Material.SPLASH_POTION
                && material != Material.LINGERING_POTION) {
            plugin.getLogger().warning("Unknown custom potion material for " + id);
            return null;
        }
        ItemStack item = new ItemStack(material);
        if (!(item.getItemMeta() instanceof PotionMeta meta)) return null;
        meta.setDisplayName(ItemStyle.boldGradient(config.getString(path + ".name", id), id.hashCode()));
        List<String> lore = config.getStringList(path + ".lore");
        if (lore.isEmpty()) lore = List.of("§8✦ §7Особое зелье NewYear");
        meta.setLore(lore);
        String color = config.getString(path + ".color", "55CCFF").replace("#", "");
        try {
            meta.setColor(Color.fromRGB(Integer.parseInt(color, 16)));
        } catch (IllegalArgumentException ignored) {
            meta.setColor(Color.fromRGB(85, 204, 255));
        }
        ConfigurationSection effects = config.getConfigurationSection(path + ".effects");
        if (effects != null) {
            for (String effectName : effects.getKeys(false)) {
                PotionEffectType type = Registry.MOB_EFFECT.get(NamespacedKey.minecraft(effectName.toLowerCase(Locale.ROOT)));
                if (type == null) {
                    plugin.getLogger().warning("Unknown potion effect " + effectName + " in " + path);
                    continue;
                }
                int duration = Math.max(1, effects.getInt(effectName + ".duration-seconds", 30)) * 20;
                int amplifier = Math.max(0, Math.min(4, effects.getInt(effectName + ".amplifier", 0)));
                boolean particles = config.getBoolean(path + ".particles", true);
                meta.addCustomEffect(new PotionEffect(type, duration, amplifier, true, particles, particles), true);
            }
        }
        meta.getPersistentDataContainer().set(potionKey, PersistentDataType.STRING, id);
        boolean stackingEnabled = plugin.getConfigManager().getSettings().getBoolean("potion-stacking.enabled",
                config.getBoolean("enabled", true));
        if (stackingEnabled) {
            int stackLimit = plugin.getConfigManager().getSettings().getInt("potion-stacking.max-stack-size",
                    config.getInt("max-stack-size", 64));
            meta.setMaxStackSize(Math.max(1, Math.min(99, stackLimit)));
        }
        item.setItemMeta(meta);
        return item;
    }

    public boolean isCustomPotion(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(potionKey, PersistentDataType.STRING);
    }

    public String getPotionId(ItemStack item) {
        if (!isCustomPotion(item)) return null;
        return item.getItemMeta().getPersistentDataContainer().get(potionKey, PersistentDataType.STRING);
    }
}
