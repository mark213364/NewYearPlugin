package ru.example.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import ru.example.newyear.NewYearPlugin;

public class GUIListener implements Listener {
    private final NewYearPlugin plugin;

    public GUIListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (plugin.getArtifactGUI().isInventory(top)\n                || plugin.getExchangeGUI().isExchangeInventory(top)
                || plugin.getRouletteGUI().isRouletteInventory(top)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player player) {
            plugin.getRouletteGUI().handleClose(e.getInventory());
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (plugin.getArtifactGUI().isInventory(top)) {\n            e.setCancelled(true);\n            if (e.getWhoClicked() instanceof Player player && e.getClickedInventory() == top) {\n                plugin.getArtifactGUI().handleClick(player, top, e.getRawSlot());\n            }\n            return;\n        }\n        if (plugin.getExchangeGUI().isExchangeInventory(top)) {
            e.setCancelled(true);
            if (!(e.getWhoClicked() instanceof Player player)) return;
            if (e.getClickedInventory() != top) return;
            boolean rightClick = e.getClick() == ClickType.RIGHT;
            if (e.getClick() != ClickType.LEFT && !rightClick) return;
            plugin.getExchangeGUI().handleClick(player, e.getRawSlot(), rightClick);
            return;
        }
        if (plugin.getRouletteGUI().isRouletteInventory(top)) {
            e.setCancelled(true);
        }
    }
}