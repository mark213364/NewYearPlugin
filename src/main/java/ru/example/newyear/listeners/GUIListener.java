package ru.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import ru.newyear.NewYearPlugin;

public class GUIListener implements Listener {
    private final NewYearPlugin plugin;

    public GUIListener(NewYearPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        String title = e.getView().getTitle();
        if (title.equals(plugin.getExchangeGUI().getTitle())) {
            e.setCancelled(true);
            if (e.getSlot() == plugin.getExchangeGUI().getButtonSlot()) {
                plugin.getExchangeGUI().handleClick((Player) e.getWhoClicked());
            }
        } else if (title.equals(plugin.getRouletteGUI().getTitle())) {
            e.setCancelled(true);
        }
    }
}
