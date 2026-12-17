package ru.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import ru.newyear.NewYearPlugin;

public class SantaBagListener implements Listener {
    private final NewYearPlugin plugin;

    public SantaBagListener(NewYearPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if (!plugin.getPlayerDataManager().hasReceivedBag(p)) {
            plugin.getSantaBagManager().give(p);
            plugin.getPlayerDataManager().markReceivedBag(p);
        }
        plugin.getSantaBagManager().ensureSingle(p);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(item -> plugin.getSantaBagManager().isBag(item));
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (plugin.getSantaBagManager().isBag(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
        }
    }
}
