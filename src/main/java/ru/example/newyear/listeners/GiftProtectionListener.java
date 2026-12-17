package ru.example.newyear.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import ru.example.newyear.NewYearPlugin;

public class GiftProtectionListener implements Listener {
    private final NewYearPlugin plugin;

    public GiftProtectionListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlace(BlockPlaceEvent e) {
        if (plugin.getGiftManager().isGift(e.getItemInHand())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cПодарки нельзя ставить на пол!");
        }
    }
}
