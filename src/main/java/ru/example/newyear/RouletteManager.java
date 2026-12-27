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

        if (section == null || section.getKeys(false).isEmpty()) {
            plugin.getLogger().warning("RouletteManager: секция roulette.rewards пуста — загружаю стандартный набор наград.");
            addDefaultRewards();
            return;
        }

        for (String key : section.getKeys(false)) {
            String potionId = section.getString(key + ".potion-id", "");
            String matName = section.getString(key + ".material", potionId.isBlank() ? "DIAMOND" : "POTION");
            Material material = Material.matchMaterial(matName);
            if (material == null) {
                plugin.getLogger().warning("RouletteManager: неизвестный материал " + matName + " для " + key);
                continue;
            }
            int amount = section.getInt(key + ".amount", 1);
            int weight = section.getInt(key + ".weight", 1);
            if (amount <= 0 || weight <= 0) {
                plugin.getLogger().warning("RouletteManager: пропущена награда " + key
                        + " — amount и weight должны быть больше нуля.");
                continue;
            }
            rewards.add(new Reward(plugin, key, material, amount, weight, potionId));
        }

        plugin.getLogger().info("RouletteManager: загружено наград = " + rewards.size());
        for (Reward r : rewards) {
            plugin.getLogger().info("  - " + r.id + " (" + r.material + " x" + r.amount + ", weight=" + r.weight + ")");
        }
    }

    private void addDefaultRewards() {
        rewards.add(new Reward(plugin, "diamond", Material.DIAMOND, 8, 30));
        rewards.add(new Reward(plugin, "iron", Material.IRON_INGOT, 16, 25));
        rewards.add(new Reward(plugin, "gold", Material.GOLD_INGOT, 16, 20));
        rewards.add(new Reward(plugin, "netherite", Material.NETHERITE_INGOT, 1, 5));
        rewards.add(new Reward(plugin, "present", Material.PLAYER_HEAD, 3, 20));
    }

    public List<Reward> getRewards() {
        return new ArrayList<>(rewards);
    }

    public Reward pickReward() {
        if (rewards.isEmpty()) {
            plugin.getLogger().warning("RouletteManager: список наград пуст! Возвращаю алмаз.");
            return new Reward(plugin, "fallback", Material.DIAMOND, 1, 1);
        }

        long total = 0L;
        for (Reward r : rewards) total += r.weight;
        if (total <= 0L) {
            plugin.getLogger().severe("RouletteManager: сумма весов наград некорректна.");
            return new Reward(plugin, "fallback", Material.DIAMOND, 1, 1);
        }
        long roll = random.nextLong(total);

        long cumulative = 0L;
        for (Reward r : rewards) {
            cumulative += r.weight;
            if (roll < cumulative) return r;
        }
        return rewards.get(0);
    }

    public static class Reward {
        private final NewYearPlugin plugin;
        public final String id;
        public final Material material;
        public final int amount;
        public final int weight;
        public final String potionId;

        public Reward(NewYearPlugin plugin, String id, Material material, int amount, int weight) {
            this(plugin, id, material, amount, weight, "");
        }

        public Reward(NewYearPlugin plugin, String id, Material material, int amount, int weight, String potionId) {
            this.plugin = plugin;
            this.id = id;
            this.material = material;
            this.amount = amount;
            this.weight = weight;
            this.potionId = potionId == null ? "" : potionId;
        }

        public ItemStack toItem() {
            ItemStack item;
            if (!potionId.isBlank()) {
                item = plugin.getPotionManager().createPotion(potionId);
                if (item == null) item = new ItemStack(Material.POTION);
            } else if (id.equalsIgnoreCase("santa_bag") || id.equalsIgnoreCase("santabag")) {
                item = plugin.getSantaBagManager().createBag();
            } else if (id.equalsIgnoreCase("present") || material == Material.PLAYER_HEAD) {
                item = plugin.getGiftManager().createGift();
            } else {
                item = new ItemStack(material);
            }
            int requestedAmount = id.equalsIgnoreCase("santa_bag") || id.equalsIgnoreCase("santabag")
                    ? 1 : Math.max(1, amount);
            int maxStack = Math.max(1, item.getMaxStackSize());
            item.setAmount(Math.min(requestedAmount, maxStack));
            return item;
        }
    }
}
