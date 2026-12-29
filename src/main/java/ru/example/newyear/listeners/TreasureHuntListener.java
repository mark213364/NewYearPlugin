package ru.example.newyear.listeners;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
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
        plugin.getTreasureHuntManager().startOpening(event.getPlayer(), event.getClickedBlock());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureBreak(BlockBreakEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureChest(event.getBlock())
                || plugin.getTreasureHuntManager().isProtectedStructureBlock(event.getBlock())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cЭлементы праздничной охоты нельзя сломать!");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTreasureOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof org.bukkit.entity.Player player
                && plugin.getTreasureHuntManager().isTreasureInventory(event.getInventory())) {
            org.bukkit.Location location = plugin.getTreasureHuntManager().getActiveChest();
            if (location != null) {
                String eventId = location.getWorld().getUID() + "_" + location.getBlockX()
                        + "_" + location.getBlockY() + "_" + location.getBlockZ();
                plugin.getProgressManager().recordTreasureOpen(player, eventId);
            }
        }
    }

    @EventHandler
    public void onTreasureClose(InventoryCloseEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getInventory())) {
            plugin.getTreasureHuntManager().persistSharedInventory();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureClick(InventoryClickEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getView().getTopInventory())) {
            if (event.getRawSlot() >= 0 && event.getRawSlot() < 54
                    && plugin.getTreasureHuntManager().isTreasureDecorationSlot(event.getRawSlot())) {
                event.setCancelled(true);
                return;
            }
            plugin.getTreasureHuntManager().checkEmptyNextTick();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreasureDrag(InventoryDragEvent event) {
        if (plugin.getTreasureHuntManager().isTreasureInventory(event.getView().getTopInventory())) {
            for (int rawSlot : event.getRawSlots()) {
                if (rawSlot >= 0 && rawSlot < 54
                        && plugin.getTreasureHuntManager().isTreasureDecorationSlot(rawSlot)) {
                    event.setCancelled(true);
                    return;
                }
            }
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
        event.blockList().removeIf(block -> plugin.getTreasureHuntManager().isTreasureChest(block)
                || plugin.getTreasureHuntManager().isProtectedStructureBlock(block));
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
