package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class NewYearPassManager {
    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final NamespacedKey premiumAccessKey;
    public static final int MAX_LEVEL = 60;

    public NewYearPassManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "new-year-pass.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        this.premiumAccessKey = new NamespacedKey(plugin, "premium_pass_access");
    }

    private String base(UUID uuid) { return "players." + uuid + "."; }

    public int getXp(UUID uuid) { return data.getInt(base(uuid) + "xp", 0); }

    public int getLevel(UUID uuid) {
        int xp = getXp(uuid);
        int level = 0;
        while (level < MAX_LEVEL && xp >= xpForNextLevel(level)) {
            xp -= xpForNextLevel(level);
            level++;
        }
        return level;
    }

    public int getProgressXp(UUID uuid) {
        int xp = getXp(uuid);
        for (int level = 0; level < getLevel(uuid); level++) xp -= xpForNextLevel(level);
        return xp;
    }

    public int xpForNextLevel(int currentLevel) {
        return 100 + currentLevel * 25;
    }

    public void addXp(Player player, int amount, String reason) {
        if (amount <= 0) return;
        UUID uuid = player.getUniqueId();
        int oldLevel = getLevel(uuid);
        int total = Math.min(1000000, getXp(uuid) + amount);
        data.set(base(uuid) + "xp", total);
        int newLevel = getLevel(uuid);
        if (newLevel > oldLevel) {
            player.sendMessage("§6✦ §aНовогодний пропуск: §eуровень " + newLevel + "!");
            player.sendTitle("§6Пропуск повышен!", "§eУровень " + newLevel, 5, 35, 10);
        } else {
            player.sendMessage("§b+" + amount + " XP §7к новогоднему пропуску §8(" + reason + ")");
        }
        save();
    }

    public ItemStack createPremiumAccessItem() {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§6§l✦ §e§lПРЕМИУМ §f§lДОСТУП");
        meta.setLore(List.of("§fОдноразовый предмет", "§eОткрывает §6премиум-ветку", "§6ПКМ §f— §eактивировать доступ"));
        meta.getPersistentDataContainer().set(premiumAccessKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isPremiumAccessItem(ItemStack item) {
        if (item == null || item.getType() != Material.PAPER || !item.hasItemMeta()) return false;
        Byte marker = item.getItemMeta().getPersistentDataContainer().get(premiumAccessKey, PersistentDataType.BYTE);
        return marker != null && marker == (byte) 1;
    }

    public boolean isPremium(UUID uuid) {
        return data.getBoolean(base(uuid) + "premium", false);
    }

    public void setPremium(UUID uuid, boolean enabled) {
        data.set(base(uuid) + "premium", enabled);
        save();
    }

    public boolean isClaimed(UUID uuid, int level, boolean premium) {
        return data.getBoolean(base(uuid) + "claimed." + (premium ? "premium." : "free.") + level, false);
    }

    public boolean claim(Player player, int level, boolean premium) {
        UUID uuid = player.getUniqueId();
        if (level < 1 || level > MAX_LEVEL || getLevel(uuid) < level) return false;
        if (premium && !isPremium(uuid)) return false;
        if (isClaimed(uuid, level, premium)) return false;
        String claimPath = base(uuid) + "claimed." + (premium ? "premium." : "free.") + level;
        List<ItemStack> rewards = createRewards(level, premium);
        if (rewards.isEmpty()) return false;
        data.set(claimPath, true);
        if (!save()) {
            data.set(claimPath, null);
            return false;
        }
        for (ItemStack reward : rewards) {
            player.getInventory().addItem(reward).values().forEach(item ->
                    player.getWorld().dropItemNaturally(player.getLocation(), item));
        }
        player.sendMessage("§aНаграда " + (premium ? "премиум" : "бесплатной") + " ветки за уровень " + level + " получена!");
        return true;
    }

    public String rewardName(int level, boolean premium) {
        List<ItemStack> rewards = createRewards(level, premium);
        return rewards.stream().map(item -> {
            String name = item.hasItemMeta() && item.getItemMeta().hasDisplayName()
                    ? item.getItemMeta().getDisplayName()
                    : item.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
            return item.getAmount() + "× " + name;
        }).reduce((a, b) -> a + ", " + b).orElse("Награда");
    }

    private List<ItemStack> createRewards(int level, boolean premium) {
        List<ItemStack> out = new ArrayList<>();
        if (premium) {
            String potion = switch (level) {
                case 2 -> "firecracker"; case 5 -> "paladin"; case 8 -> "anger";
                case 12 -> "holy_water"; case 16 -> "assassin"; case 20 -> "ramashin";
                case 24 -> "sleeping"; case 27 -> "paladin"; default -> null;
            };
            if (potion != null) {
                ItemStack custom = plugin.getPotionManager().createPotion(potion);
                if (custom != null) { custom.setAmount(level == 20 ? 2 : 1); out.add(custom); }
            }
            switch (level) {
                case 1 -> add(out, Material.DIAMOND, 8);
                case 3 -> { add(out, Material.DIAMOND_HELMET, 1); out.add(plugin.getArtifactManager().createItem("abanta")); }
                case 4 -> add(out, Material.DIAMOND_CHESTPLATE, 1);
                case 5 -> out.add(plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.ICE_TRAP));
                case 6 -> add(out, Material.DIAMOND_LEGGINGS, 1);
                case 7 -> add(out, Material.DIAMOND_BOOTS, 1);
                case 9 -> add(out, Material.DIAMOND_PICKAXE, 1);
                case 10 -> { add(out, Material.DIAMOND_SWORD, 1); out.add(plugin.getArtifactManager().createItem("iaso")); }
                case 11 -> add(out, Material.GOLD_BLOCK, 4);
                case 12 -> out.add(plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.NORTH_WIND));
                case 13 -> add(out, Material.DIAMOND_AXE, 1);
                case 14 -> add(out, Material.DIAMOND_SHOVEL, 1);
                case 15 -> add(out, Material.NETHERITE_SCRAP, 4);
                case 17 -> add(out, Material.DIAMOND, 16);
                case 18 -> add(out, Material.ENCHANTED_GOLDEN_APPLE, 2);
                case 19 -> { add(out, Material.ANCIENT_DEBRIS, 6); out.add(plugin.getArtifactManager().createItem("skifa")); }
                case 21 -> add(out, Material.NETHERITE_INGOT, 1);
                case 22 -> add(out, Material.TOTEM_OF_UNDYING, 1);
                case 23 -> add(out, Material.DIAMOND_BLOCK, 3);
                case 24 -> out.add(plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.SNOW_WALL));
                case 25 -> add(out, Material.NETHERITE_SCRAP, 10);
                case 26 -> add(out, Material.GOLDEN_APPLE, 8);
                case 27 -> { add(out, Material.TOTEM_OF_UNDYING, 1); out.add(plugin.getArtifactManager().createItem("athena")); }
                case 28 -> add(out, Material.NETHERITE_INGOT, 2);
                case 29 -> add(out, Material.DIAMOND_BLOCK, 5);
                case 30 -> {
                    add(out, Material.NETHERITE_HELMET, 1);
                    add(out, Material.NETHERITE_CHESTPLATE, 1);
                    add(out, Material.NETHERITE_LEGGINGS, 1);
                    add(out, Material.NETHERITE_BOOTS, 1);
                    add(out, Material.NETHERITE_SWORD, 1);
                    add(out, Material.NETHERITE_PICKAXE, 1);
                    add(out, Material.NETHERITE_AXE, 1);
                    add(out, Material.NETHERITE_SHOVEL, 1);
                }
                default -> { if (out.isEmpty()) add(out, Material.GOLD_INGOT, 24 + level); }
            }
        } else {
            switch (level) {
                case 1 -> add(out, Material.IRON_INGOT, 24);
                case 2 -> add(out, Material.GOLD_INGOT, 16);
                case 3 -> add(out, Material.DIAMOND, 4);
                case 4 -> add(out, Material.IRON_HELMET, 1);
                case 5 -> add(out, Material.IRON_CHESTPLATE, 1);
                case 6 -> add(out, Material.IRON_LEGGINGS, 1);
                case 7 -> add(out, Material.IRON_BOOTS, 1);
                case 8 -> { add(out, Material.IRON_PICKAXE, 1); out.add(plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.ICE_TRAP)); }
                case 9 -> add(out, Material.IRON_SWORD, 1);
                case 10 -> add(out, Material.EMERALD, 16);
                case 11 -> add(out, Material.DIAMOND, 8);
                case 12 -> add(out, Material.DIAMOND_HELMET, 1);
                case 13 -> add(out, Material.DIAMOND_CHESTPLATE, 1);
                case 14 -> add(out, Material.DIAMOND_LEGGINGS, 1);
                case 15 -> add(out, Material.DIAMOND_BOOTS, 1);
                case 16 -> add(out, Material.DIAMOND_PICKAXE, 1);
                case 17 -> add(out, Material.DIAMOND_SWORD, 1);
                case 18 -> { add(out, Material.GOLD_INGOT, 32); out.add(plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.NORTH_WIND)); }
                case 19 -> add(out, Material.IRON_BLOCK, 8);
                case 20 -> add(out, Material.NETHERITE_SCRAP, 3);
                case 21 -> add(out, Material.DIAMOND, 12);
                case 22 -> add(out, Material.DIAMOND_AXE, 1);
                case 23 -> add(out, Material.DIAMOND_SHOVEL, 1);
                case 24 -> add(out, Material.ANCIENT_DEBRIS, 3);
                case 25 -> add(out, Material.GOLD_BLOCK, 4);
                case 26 -> { add(out, Material.EMERALD_BLOCK, 3); out.add(plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.SNOW_WALL)); }
                case 27 -> add(out, Material.ENCHANTED_GOLDEN_APPLE, 1);
                case 28 -> add(out, Material.NETHERITE_SCRAP, 6);
                case 29 -> add(out, Material.DIAMOND_BLOCK, 2);
                case 30 -> { add(out, Material.TOTEM_OF_UNDYING, 1); add(out, Material.DIAMOND, 16); }
                default -> {
                    if (level % 10 == 0) add(out, Material.DIAMOND, 4 + level / 10);
                    else if (level % 5 == 0) add(out, Material.GOLD_INGOT, 12 + level);
                    else add(out, Material.IRON_INGOT, 16 + level);
                }
            }
        }
        return out;
    }

    private void add(List<ItemStack> rewards, Material material, int amount) {
        rewards.add(new ItemStack(material, amount));
    }

    public boolean save() {
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            Files.createDirectories(file.getParentFile().toPath());
            data.save(temp);
            try { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить new-year-pass.yml: " + ex.getMessage());
            try { Files.deleteIfExists(temp.toPath()); } catch (IOException ignored) { }
            return false;
        }
    }
}
