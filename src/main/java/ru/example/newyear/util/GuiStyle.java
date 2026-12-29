package ru.example.newyear.util;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Consistent winter-night visual language for every plugin inventory.
 */
public final class GuiStyle {
    private GuiStyle() { }

    public static void fill(Inventory inventory) {
        if (inventory == null || inventory.getSize() % 9 != 0) return;
        int rows = inventory.getSize() / 9;
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) != null) continue;
            int row = slot / 9;
            int column = slot % 9;
            boolean corner = (row == 0 || row == rows - 1) && (column == 0 || column == 8);
            boolean edge = row == 0 || row == rows - 1 || column == 0 || column == 8;
            Material material;
            if (corner) material = Material.CYAN_STAINED_GLASS_PANE;
            else if (edge) material = Material.BLUE_STAINED_GLASS_PANE;
            else material = ((row + column) % 2 == 0)
                    ? Material.GRAY_STAINED_GLASS_PANE : Material.LIGHT_BLUE_STAINED_GLASS_PANE;
            inventory.setItem(slot, pane(material));
        }
    }

    /** Adds a restrained section marker without replacing existing menu items. */
    public static void accent(Inventory inventory, int row) {
        if (inventory == null || row < 0 || row >= inventory.getSize() / 9) return;
        for (int column = 1; column < 8; column++) {
            int slot = row * 9 + column;
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, pane(Material.CYAN_STAINED_GLASS_PANE));
            }
        }
    }

    private static ItemStack pane(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            item.setItemMeta(meta);
        }
        return item;
    }
}
