package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public enum Reward {
    DIAMONDS("§bАлмазы", new ItemStack(Material.DIAMOND, 8)),
    IRON("§7Железо", new ItemStack(Material.IRON_INGOT, 16)),
    GOLD("§6Золото", new ItemStack(Material.GOLD_INGOT, 16)),
    EMERALDS("§aИзумруды", new ItemStack(Material.EMERALD, 4)),
    EXPERIENCE("§3Опыт", new ItemStack(Material.EXPERIENCE_BOTTLE, 8)),
    BREAD("§eХлеб", new ItemStack(Material.BREAD, 16)),
    ARROWS("§fСтрелы", new ItemStack(Material.ARROW, 32)),
    GOLDEN_APPLE("§eЗолотое яблоко", new ItemStack(Material.GOLDEN_APPLE, 1));

    private final String displayName;
    private final ItemStack item;

    Reward(String displayName, ItemStack item) {
        this.displayName = displayName;
        this.item = item;
    }

    public String getDisplayName() { return displayName; }
    public ItemStack getItem() { return item.clone(); }
}
