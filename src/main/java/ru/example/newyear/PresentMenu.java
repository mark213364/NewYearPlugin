package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class PresentMenu implements InventoryHolder {

    private final Inventory inventory;
    private final NewYearPlugin plugin;

    public PresentMenu(NewYearPlugin plugin, Player player) {
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 27, "§cСдача подарков");
        this.inventory.setItem(13, plugin.getPresentManager().createPresent());
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
