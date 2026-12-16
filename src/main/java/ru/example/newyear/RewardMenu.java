package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.Random;

public class RewardMenu implements InventoryHolder {

    private final Inventory inventory;
    private final NewYearPlugin plugin;
    private final boolean netheriteIngot;
    private final boolean netheriteUpgrade;

    public RewardMenu(NewYearPlugin plugin, Player player) {
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 54, "§6Выбери награду");

        Random random = new Random();
        // 1% на незеритовый слиток и 1% на улучшение
        this.netheriteIngot = random.nextInt(100) == 0;
        this.netheriteUpgrade = random.nextInt(100) == 0;

        // Фон: серые панели
        ItemStack grayPane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta grayMeta = grayPane.getItemMeta();
        if (grayMeta != null) {
            grayMeta.setHideTooltip(true);
            grayPane.setItemMeta(grayMeta);
        }

        // Красные панели
        ItemStack redPane = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta redMeta = redPane.getItemMeta();
        if (redMeta != null) {
            redMeta.setHideTooltip(true);
            redPane.setItemMeta(redMeta);
        }

        // Заполняем фон серыми панелями
        for (int i = 0; i < 54; i++) {
            inventory.setItem(i, grayPane);
        }

        // Красные панели в шахматном порядке (как на скриншоте)
        int[] redSlots = {
                11, 13, 15,
                19, 21, 23, 25,
                28, 30, 32, 34,
                37, 39, 41, 43
        };
        for (int slot : redSlots) {
            inventory.setItem(slot, redPane);
        }

        // Слоты для наград по скриншоту
        int[] rewardSlots = {
                10, 12, 16, 18,     // ряд 2
                20, 22, 24,         // ряд 3
                29, 31, 33,         // ряд 4
                38, 42, 44          // ряд 5
        };

        Reward[] rewards = Reward.values();
        for (int i = 0; i < rewards.length && i < rewardSlots.length; i++) {
            inventory.setItem(rewardSlots[i], rewardItem(rewards[i].getItem(), rewards[i].getDisplayName()));
        }

        // Незеритовый слиток (слот 14) — 1%
        if (netheriteIngot) {
            ItemStack netherite = new ItemStack(Material.NETHERITE_INGOT, 1);
            ItemMeta meta = netherite.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§5§lНезеритовый слиток");
                meta.setLore(List.of("§7Редкая награда (1%)"));
                netherite.setItemMeta(meta);
            }
            inventory.setItem(14, netherite);
        }

        // Незеритовое улучшение (слот 40) — 1%
        if (netheriteUpgrade) {
            ItemStack upgrade = new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1);
            ItemMeta meta = upgrade.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§5§lНезеритовое улучшение");
                meta.setLore(List.of("§7Редкая награда (1%)"));
                upgrade.setItemMeta(meta);
            }
            inventory.setItem(40, upgrade);
        }
    }

    private ItemStack rewardItem(ItemStack item, String name) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean isNetheriteIngot() { return netheriteIngot; }
    public boolean isNetheriteUpgrade() { return netheriteUpgrade; }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
