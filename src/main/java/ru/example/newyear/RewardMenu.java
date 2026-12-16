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
    private final boolean netheriteAvailable;

    public RewardMenu(NewYearPlugin plugin, Player player) {
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 54, "§6Выбери награду");

        Random random = new Random();
        this.netheriteAvailable = random.nextInt(100) == 0;

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30
        };

        Reward[] rewards = Reward.values();
        for (int i = 0; i < rewards.length && i < slots.length; i++) {
            inventory.setItem(slots[i], rewardItem(rewards[i].getItem(), rewards[i].getDisplayName()));
        }

        if (netheriteAvailable) {
            ItemStack netherite = new ItemStack(Material.NETHERITE_INGOT, 1);
            ItemMeta meta = netherite.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§5§lНезеритовый слиток + улучшение");
                meta.setLore(List.of("§7Редкая награда"));
                netherite.setItemMeta(meta);
            }
            inventory.setItem(40, netherite);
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

    public boolean isNetheriteAvailable() {
        return netheriteAvailable;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
