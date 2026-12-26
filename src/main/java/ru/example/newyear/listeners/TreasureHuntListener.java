package ru.example.newyear.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import ru.example.newyear.NewYearPlugin;

public class TreasureHuntListener implements Listener {
    private final NewYearPlugin plugin;

    public TreasureHuntListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || !plugin.getTreasureHuntManager().isTreasureChest(event.getClickedBlock())) return;
        event.setCancelled(true);
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND) return;
        plugin.getTreasureHuntManager().startOpening(event.getPlayer());
    }

    @EventHandler
    public void onOpeningMove(PlayerMoveEvent event) {
        if (event.getTo() == null || event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) return;
        // The manager performs the authoritative distance check once per second.
    }

    @EventHandler
    public void onOpeningQuit(PlayerQuitEvent event) {
        plugin.getTreasureHuntManager().cancelOpening(event.getPlayer(), "§cОткрытие отменено: вы вышли с сервера.");
    }

    @EventHandler(ignoreCancelled = true)
    public void onOpeningDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof org.bukkit.entity.Player player) {
            plugin.getTreasureHuntManager().cancelOpening(player, "§cОткрытие отменено: вам помешали!");
        }
    }

    @EventHandler
    public void onOpeningDeath(PlayerDeathEvent event) {
        plugin.getTreasureHuntManager().cancelOpening(event.getEntity(), "§cОткрытие отменено: вы умерли.");
    }

    @EventHandler
    public void onOpeningWorldChange(PlayerChangedWorldEvent event) {
        plugin.getTreasureHuntManager().cancelOpening(event.getPlayer(), "§cОткрытие отменено: вы сменили мир.");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureBreak(BlockBreakEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureChest(event.getBlock())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cЭтот праздничный сундук нельзя сломать!");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureClick(InventoryClickEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getView().getTopInventory())) {
            plugin.getTreasureHuntManager().checkEmptyNextTick();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureDrag(InventoryDragEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getView().getTopInventory())) {
            plugin.getTreasureHuntManager().checkEmptyNextTick();
        }
    }

    @EventHandler
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getSource())
                || plugin.getTreasureHuntManager().isTreasureInventory(event.getDestination())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getInventory())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onExplosion(EntityExplodeEvent event) {
        event.blockList().removeIf(plugin.getTreasureHuntManager()::isTreasureChest);
    }

    @EventHandler
    public void onBlockExplosion(BlockExplodeEvent event) {
        event.blockList().removeIf(plugin.getTreasureHuntManager()::isTreasureChest);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawnerPlace(BlockPlaceEvent event) {
        plugin.getTreasureHuntManager().placeSpawner(event.getBlockPlaced(), event.getItemInHand());
    }
}
