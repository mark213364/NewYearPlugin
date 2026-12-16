package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public class PresentMenu implements InventoryHolder {

    private final Inventory inventory;
    private final NewYearPlugin plugin;

    public PresentMenu(NewYearPlugin plugin, Player player) {
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 27, "§cСдача подарков");

        // Голова-подарок по центру (слот 13)
        this.inventory.setItem(13, plugin.getPresentManager().createPresent());

        // Индикатор режима (слот 22)
        boolean stackMode = plugin.getPresentListener().isStackMode(player);
        ItemStack modeItem = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta meta = modeItem.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(stackMode ? "§cРежим: СТАК (64)" : "§aРежим: 1 шт.");
            modeItem.setItemMeta(meta);
        }
        this.inventory.setItem(22, modeItem);
    }

    public void open() {
        // открытие выполняется в listener/команде через player.openInventory
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
