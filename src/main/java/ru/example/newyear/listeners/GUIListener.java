package ru.example.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import ru.example.newyear.NewYearPlugin;

public class GUIListener implements Listener {
    private final NewYearPlugin plugin;

    public GUIListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        String title = e.getView().getTitle();

        if (title.equals(plugin.getExchangeGUI().getTitle())) {
            e.setCancelled(true);

            if (!(e.getWhoClicked() instanceof Player p)) return;

            boolean rightClick = e.getClick() == ClickType.RIGHT
                    || e.getClick() == ClickType.SHIFT_RIGHT;

            plugin.getExchangeGUI().handleClick(p, e.getRawSlot(), rightClick);
        } else if (title.equals(plugin.getRouletteGUI().getTitle())) {
            e.setCancelled(true);
        }
    }
}
