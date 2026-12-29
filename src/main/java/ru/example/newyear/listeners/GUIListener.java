package ru.example.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.entity.Monster;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.block.Action;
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
        if (plugin.getEnchantmentGUI().isInventory(top)
                || plugin.getArtifactGUI().isInventory(top)
                || plugin.getHubGUI().isInventory(top)
                || plugin.getAdminItemsGUI().isInventory(top)
                || plugin.getGoldenRouletteGUI().isInventory(top)
                || plugin.getExchangeGUI().isExchangeInventory(top)
                || plugin.getRouletteGUI().isRouletteInventory(top)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (e.getPlayer() instanceof Player player) {
            plugin.getRouletteGUI().handleClose(e.getInventory());
            plugin.getHubGUI().stopAnimation(player);
            if (plugin.getGoldenRouletteGUI().isInventory(e.getInventory())) {
                plugin.getGoldenRouletteGUI().stop(player);
            }
        }
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (plugin.getEnchantmentGUI().isInventory(top)) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player player && e.getClickedInventory() == top) {
                plugin.getEnchantmentGUI().handleClick(player, top, e.getRawSlot());
            }
            return;
        }
        if (plugin.getArtifactGUI().isInventory(top)) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player player && e.getClickedInventory() == top) {
                plugin.getArtifactGUI().handleClick(player, top, e.getRawSlot());
            }
            return;
        }
        if (plugin.getAdminItemsGUI().isInventory(top)) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player player && e.getClickedInventory() == top) {
                plugin.getAdminItemsGUI().handleClick(player, top, e.getRawSlot());
            }
            return;
        }
        if (plugin.getHubGUI().isInventory(top)) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player player && e.getClickedInventory() == top) {
                plugin.getHubGUI().handleClick(player, top, e.getRawSlot(), e.getClick() == ClickType.RIGHT);
            }
            return;
        }
        if (plugin.getGoldenRouletteGUI().isInventory(top)) {
            e.setCancelled(true);
            if (e.getWhoClicked() instanceof Player player && e.getClickedInventory() == top) {
                if (e.getRawSlot() == 13) plugin.getGoldenRouletteGUI().click(player);
                else if (e.getRawSlot() == 22) plugin.getHubGUI().openMain(player);
            }
            return;
        }
        if (plugin.getExchangeGUI().isExchangeInventory(top)) {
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

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGoldenGiftUse(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND
                || (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK)) return;
        if (plugin.getNewYearPassManager().isPremiumAccessItem(event.getItem())) {
            event.setCancelled(true);
            Player player = event.getPlayer();
            if (plugin.getNewYearPassManager().isPremium(player.getUniqueId())) {
                player.sendMessage("§cПремиум-доступ к пропуску уже открыт.");
                return;
            }
            plugin.getNewYearPassManager().setPremium(player.getUniqueId(), true);
            org.bukkit.inventory.ItemStack hand = event.getItem();
            if (hand.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
            else hand.setAmount(hand.getAmount() - 1);
            player.sendMessage("§6✦ §aПремиум-ветка новогоднего пропуска успешно открыта!");
            return;
        }
        if (!plugin.getGoldenGiftManager().isGift(event.getItem())) return;
        event.setCancelled(true);
        plugin.getGoldenRouletteGUI().open(event.getPlayer());
    }


    private boolean containsGoldenGift(org.bukkit.inventory.ItemStack[] matrix) {
        for (org.bukkit.inventory.ItemStack item : matrix) {
            if (plugin.getGoldenGiftManager().isGift(item)) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareGoldenGiftCraft(PrepareItemCraftEvent event) {
        if (containsGoldenGift(event.getInventory().getMatrix())) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGoldenGiftCraft(CraftItemEvent event) {
        if (containsGoldenGift(event.getInventory().getMatrix())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPremiumAccessPlace(BlockPlaceEvent event) {
        if (plugin.getNewYearPassManager().isPremiumAccessItem(event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cПредмет «ПРЕМИУМ ДОСТУП» нельзя поставить.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onGoldenGiftPlace(BlockPlaceEvent event) {
        if (plugin.getGoldenGiftManager().isGift(event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cЗолотой подарок нельзя поставить как обычный блок.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getProgressManager().applyTitle(event.getPlayer());
        plugin.getProgressManager().claimPending(event.getPlayer());
    }

    @EventHandler
    public void onMobKill(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Monster) || event.getEntity().getKiller() == null) return;
        if (plugin.getGrinchManager().isBoss(event.getEntity())
                || plugin.getGrinchManager().isMinion(event.getEntity())
                || plugin.getHolidayBossManager().isBoss(event.getEntity())
                || plugin.getHolidayBossManager().isBossMinion(event.getEntity())) return;
        plugin.getProgressManager().addStat(event.getEntity().getKiller(), "kills", 1);
    }
}