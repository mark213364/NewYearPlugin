package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.*;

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
        ConfigurationSection section = plugin.getConfigManager().getSettings()
                .getConfigurationSection("roulette.rewards");
        if (section == null) return;
        for (String key : section.getKeys(false)) {
            String mat = section.getString(key + ".material", "DIAMOND");
            int amount = section.getInt(key + ".amount", 1);
            int weight = section.getInt(key + ".weight", 1);
            rewards.add(new Reward(key, Material.valueOf(mat), amount, weight));
        }
    }

    public Reward pickReward() {
        int total = rewards.stream().mapToInt(r -> r.weight).sum();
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
