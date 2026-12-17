package ru.example.newyear.listeners;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import ru.example.newyear.NewYearPlugin;

public class SantaBagListener implements Listener {
    private final NewYearPlugin plugin;
    private final NamespacedKey receivedKey;

    public SantaBagListener(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.receivedKey = new NamespacedKey(plugin, "received_santa_bag");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();

        // ВРЕМЕННО: сбрасываем старый флаг, чтобы мешок выдался заново
        p.getPersistentDataContainer().remove(receivedKey);

        boolean received = plugin.getPlayerDataManager().hasReceivedBag(p);
        plugin.getLogger().info("SantaBagListener: hasReceivedBag(" + p.getName() + ") = " + received);

        if (!received) {
            plugin.getSantaBagManager().give(p);
            plugin.getPlayerDataManager().markReceivedBag(p);
            plugin.getLogger().info("SantaBagListener: мешок выдан игроку " + p.getName());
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

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (plugin.getSantaBagManager().isBag(e.getItem())) {
            e.setCancelled(true);
            plugin.getExchangeGUI().open(e.getPlayer());
        }
    }
}
