package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public enum Reward {
    DIAMONDS("§bАлмазы", new ItemStack(Material.DIAMOND, 8)),
    IRON("§7Железо", new ItemStack(Material.IRON_INGOT, 16)),
    GOLD("§6Золото", new ItemStack(Material.GOLD_INGOT, 16)),
    EMERALDS("§aИзумруды", new ItemStack(Material.EMERALD, 4)),
    COAL("§8Уголь", new ItemStack(Material.COAL, 16)),
    COPPER("§cМедь", new ItemStack(Material.COPPER_INGOT, 16)),
    LAPIS("§9Лазурит", new ItemStack(Material.LAPIS_LAZULI, 8)),
    REDSTONE("§cКрасная пыль", new ItemStack(Material.REDSTONE, 16)),
    BREAD("§eХлеб", new ItemStack(Material.BREAD, 16)),
    GOLDEN_APPLE("§eЗолотое яблоко", new ItemStack(Material.GOLDEN_APPLE, 1)),
    EXPERIENCE("§3Опыт", new ItemStack(Material.EXPERIENCE_BOTTLE, 8)),
    ENDER_PEARL("§5Жемчуг Края", new ItemStack(Material.ENDER_PEARL, 2)),
    SLIME("§aСлизь", new ItemStack(Material.SLIME_BALL, 16)),
    LEATHER("§6Кожа", new ItemStack(Material.LEATHER, 16)),
    OBSIDIAN("§5Обсидиан", new ItemStack(Material.OBSIDIAN, 16)),
    PHANTOM_MEMBRANE("§fФантомная перепонка", new ItemStack(Material.PHANTOM_MEMBRANE, 4)),
    COPPER_BULB("§6Медная лампа", new ItemStack(Material.COPPER_BULB, 2));

    private final String displayName;
    private final ItemStack item;

    Reward(String displayName, ItemStack item) {
        this.displayName = displayName;
        this.item = item;
    }

    public String getDisplayName() { return displayName; }
    public ItemStack getItem() { return item.clone(); }
}
