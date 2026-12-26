package ru.example.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.InventoryPickupItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.inventory.ClickType;
import ru.example.newyear.NewYearPlugin;

public class SantaBagListener implements Listener {
    private final NewYearPlugin plugin;

    public SantaBagListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        if ((!plugin.getPlayerDataManager().hasReceivedBag(p)
                || plugin.getSantaBagManager().countBags(p) == 0)
                && plugin.getSantaBagManager().give(p)) {
            plugin.getPlayerDataManager().markReceivedBag(p);
        }
        plugin.getSantaBagManager().ensureSingle(p);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void retryBagAfterInventorySpace(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || plugin.getSantaBagManager().countBags(player) > 0
                    || plugin.getSantaBagManager().isBag(player.getItemOnCursor())
                    || plugin.getSantaBagManager().isBag(player.getInventory().getItemInOffHand())
                    || player.getInventory().firstEmpty() < 0) return;
            if (plugin.getSantaBagManager().give(player)) {
                plugin.getPlayerDataManager().markReceivedBag(player);
            }
        });
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void retryBagAfterInventoryDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player player)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || plugin.getSantaBagManager().countBags(player) > 0
                    || plugin.getSantaBagManager().isBag(player.getItemOnCursor())
                    || plugin.getSantaBagManager().isBag(player.getInventory().getItemInOffHand())
                    || player.getInventory().firstEmpty() < 0) return;
            if (plugin.getSantaBagManager().give(player)) {
                plugin.getPlayerDataManager().markReceivedBag(player);
            }
        });
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player player = e.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline()) return;
            plugin.getSantaBagManager().ensureSingle(player);
            if (plugin.getSantaBagManager().countBags(player) == 0) {
                plugin.getSantaBagManager().give(player);
            }
        });
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        e.getDrops().removeIf(item -> plugin.getSantaBagManager().isBag(item));
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        if (plugin.getSantaBagManager().isBag(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage("§cМешок Санты нельзя выбрасывать.");
        }
    }

    // Запрещаем перенос мешка в любые верхние инвентари: сундуки, эндер-сундуки,
    // шалкеры, бочки, печи, воронки и контейнеры сторонних плагинов.
    @EventHandler
    public void onInventoryClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Inventory top = e.getView().getTopInventory();
        boolean bagInClickedSlot = plugin.getSantaBagManager().isBag(e.getCurrentItem());
        boolean bagOnCursor = plugin.getSantaBagManager().isBag(e.getCursor());

        // Запрещаем класть мешок внутрь переносимых контейнеров (например, связки).
        boolean clickedBundle = e.getCurrentItem() != null
                && (e.getCurrentItem().getType() == org.bukkit.Material.BUNDLE
                || e.getCurrentItem().getType().name().equals("RED_BUNDLE"));
        boolean cursorBundle = e.getCursor() != null
                && (e.getCursor().getType() == org.bukkit.Material.BUNDLE
                || e.getCursor().getType().name().equals("RED_BUNDLE"));
        if (top.getType() == InventoryType.PLAYER) {
            if (bagOnCursor && clickedBundle || bagInClickedSlot && cursorBundle) {
                e.setCancelled(true);
            }
            return;
        }
        boolean bagInHotbar = e.getClick() == ClickType.NUMBER_KEY
                && e.getHotbarButton() >= 0
                && plugin.getSantaBagManager().isBag(
                        e.getWhoClicked().getInventory().getItem(e.getHotbarButton()));
        boolean bagInOffhand = e.getClick() == ClickType.SWAP_OFFHAND
                && plugin.getSantaBagManager().isBag(
                        e.getWhoClicked().getInventory().getItemInOffHand());

        if (bagOnCursor && e.getRawSlot() >= 0 && e.getRawSlot() < top.getSize()
                || bagInClickedSlot && e.isShiftClick()
                || bagInHotbar && e.getRawSlot() >= 0 && e.getRawSlot() < top.getSize()
                || bagInOffhand && e.getRawSlot() >= 0 && e.getRawSlot() < top.getSize()
                || bagInClickedSlot && e.getClickedInventory() == top) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (top.getType() == InventoryType.PLAYER || !plugin.getSantaBagManager().isBag(e.getOldCursor())) return;
        if (e.getRawSlots().stream().anyMatch(slot -> slot < top.getSize())) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onHopperMove(InventoryMoveItemEvent e) {
        if (plugin.getSantaBagManager().isBag(e.getItem())) e.setCancelled(true);
    }

    @EventHandler
    public void onContainerPickup(InventoryPickupItemEvent e) {
        if (plugin.getSantaBagManager().isBag(e.getItem().getItemStack())) e.setCancelled(true);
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