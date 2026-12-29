package ru.example.newyear.util;

import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Shared visual style for plugin menus: a subtle dark canvas with a winter-blue frame.
 */
public final class GuiStyle {
    private GuiStyle() { }

    public static void fill(Inventory inventory) {
        ItemStack frame = pane(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        ItemStack background = pane(Material.BLACK_STAINED_GLASS_PANE);
        int size = inventory.getSize();
        int rows = size / 9;
        for (int slot = 0; slot < size; slot++) {
            if (inventory.getItem(slot) != null) continue;
            int row = slot / 9;
            int column = slot % 9;
            boolean edge = row == 0 || row == rows - 1 || column == 0 || column == 8;
            inventory.setItem(slot, (edge ? frame : background).clone());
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
