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
        this.inventory = Bukkit.createInventory(this, 27, "§6Выбери награду");

        Random random = new Random();
        this.netheriteAvailable = random.nextInt(100) == 0;

        inventory.setItem(10, rewardItem(Reward.DIAMONDS.getItem(), Reward.DIAMONDS.getDisplayName()));
        inventory.setItem(11, rewardItem(Reward.IRON.getItem(), Reward.IRON.getDisplayName()));
        inventory.setItem(12, rewardItem(Reward.GOLD.getItem(), Reward.GOLD.getDisplayName()));
        inventory.setItem(13, rewardItem(Reward.EMERALDS.getItem(), Reward.EMERALDS.getDisplayName()));
        inventory.setItem(14, rewardItem(Reward.EXPERIENCE.getItem(), Reward.EXPERIENCE.getDisplayName()));
        inventory.setItem(15, rewardItem(Reward.BREAD.getItem(), Reward.BREAD.getDisplayName()));
        inventory.setItem(16, rewardItem(Reward.ARROWS.getItem(), Reward.ARROWS.getDisplayName()));

        if (netheriteAvailable) {
            ItemStack netherite = new ItemStack(Material.NETHERITE_INGOT, 1);
            ItemMeta meta = netherite.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("§5§lНезеритовый слиток + улучшение");
                meta.setLore(List.of("§7Редкая награда (1%)"));
                netherite.setItemMeta(meta);
            }
            inventory.setItem(22, netherite);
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
