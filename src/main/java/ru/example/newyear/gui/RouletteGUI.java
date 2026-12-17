package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class RouletteManager {
    private final NewYearPlugin plugin;
    private final List<Reward> rewards = new ArrayList<>();
    private final Random random = new Random();

    public RouletteManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        loadRewards();
    }

    public void loadRewards() {
        rewards.clear();
        FileConfiguration settings = plugin.getConfigManager().getSettings();
        ConfigurationSection section = settings.getConfigurationSection("roulette.rewards");

        if (section == null) {
            plugin.getLogger().warning("RouletteManager: секция roulette.rewards не найдена!");
            return;
        }

        for (String key : section.getKeys(false)) {
            String matName = section.getString(key + ".material", "DIAMOND");
            Material material = Material.matchMaterial(matName);
            if (material == null) {
                plugin.getLogger().warning("RouletteManager: неизвестный материал " + matName + " для " + key);
                continue;
            }
            int amount = section.getInt(key + ".amount", 1);
            int weight = section.getInt(key + ".weight", 1);
            rewards.add(new Reward(key, material, amount, weight));
        }

        plugin.getLogger().info("RouletteManager: загружено наград = " + rewards.size());
        for (Reward r : rewards) {
            plugin.getLogger().info("  - " + r.id + " (" + r.material + " x" + r.amount + ", weight=" + r.weight + ")");
        }
    }

    public List<Reward> getRewards() {
        return new ArrayList<>(rewards);
    }

    public Reward pickReward() {
        if (rewards.isEmpty()) {
            plugin.getLogger().warning("RouletteManager: список наград пуст! Возвращаю алмаз.");
            return new Reward("fallback", Material.DIAMOND, 1, 1);
        }

        int total = 0;
        for (Reward r : rewards) total += r.weight;
        int roll = random.nextInt(total);

        int cumulative = 0;
        for (Reward r : rewards) {
            cumulative += r.weight;
            if (roll < cumulative) return r;
        }
        return rewards.get(0);
    }

    public static class Reward {
        public final String id;
        public final Material material;
        public final int amount;
        public final int weight;

        public Reward(String id, Material material, int amount, int weight) {
            this.id = id;
            this.material = material;
            this.amount = amount;
            this.weight = weight;
        }

        public ItemStack toItem() {
            return new ItemStack(material, amount);
        }
    }
}
