package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

public class PotionStackManager implements Listener {
    private final NewYearPlugin plugin;
    private BukkitTask scanTask;

    public PotionStackManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        // Keep the component on every potion, including items introduced by creative mode
        // or by another plugin after the normal inventory events have fired.
        scanTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!stackingEnabled()) return;
            int limit = configuredLimit();
            for (Player player : Bukkit.getOnlinePlayers()) {
                applyToInventory(player.getInventory(), limit);
                applyToInventory(player.getOpenInventory().getTopInventory(), limit);
                applyToCursor(player, limit);
            }
        }, 1L, 10L);
    }

    public void stop() {
        if (scanTask != null) {
            scanTask.cancel();
            scanTask = null;
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            scheduleApply(player);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !stackingEnabled()) return;
        int limit = configuredLimit();

        ItemStack current = event.getCurrentItem();
        if (isPotion(current)) {
            applyStackLimit(current, limit);
            event.setCurrentItem(current);
        }
        ItemStack cursor = event.getCursor();
        if (isPotion(cursor)) {
            applyStackLimit(cursor, limit);
            event.setCursor(cursor);
        }
        scheduleApply(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !stackingEnabled()) return;
        int limit = configuredLimit();
        for (ItemStack item : event.getNewItems().values()) {
            applyStackLimit(item, limit);
        }
        ItemStack cursor = event.getCursor();
        if (isPotion(cursor)) {
            applyStackLimit(cursor, limit);
            event.setCursor(cursor);
        }
        scheduleApply(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreativeInventoryClick(InventoryCreativeEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !stackingEnabled()) return;
        int limit = configuredLimit();

        ItemStack current = event.getCurrentItem();
        if (isPotion(current)) {
            applyStackLimit(current, limit);
            event.setCurrentItem(current);
        }
        ItemStack cursor = event.getCursor();
        if (isPotion(cursor)) {
            applyStackLimit(cursor, limit);
            event.setCursor(cursor);
        }
        scheduleApply(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player) || !stackingEnabled()) return;
        ItemStack item = event.getItem().getItemStack();
        if (!isPotion(item)) return;
        applyStackLimit(item, configuredLimit());
        event.getItem().setItemStack(item);
        scheduleApply(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scheduleApply(event.getPlayer());
    }

    private void scheduleApply(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!stackingEnabled() || !player.isOnline()) return;
            int limit = configuredLimit();
            applyToInventory(player.getInventory(), limit);
            applyToInventory(player.getOpenInventory().getTopInventory(), limit);
            applyToCursor(player, limit);
        });
    }

    private void applyToCursor(Player player, int limit) {
        ItemStack cursor = player.getItemOnCursor();
        if (!isPotion(cursor)) return;
        applyStackLimit(cursor, limit);
        player.setItemOnCursor(cursor);
    }

    private void applyToInventory(Inventory inventory, int limit) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (!isPotion(item)) continue;
            ItemStack updated = item.clone();
            applyStackLimit(updated, limit);
            inventory.setItem(slot, updated);
        }
    }

    private boolean stackingEnabled() {
        return plugin.getConfigManager().getSettings().getBoolean("potion-stacking.enabled",
                plugin.getPotionsConfig().getBoolean("enabled", true));
    }

    private int configuredLimit() {
        int configured = plugin.getConfigManager().getSettings().getInt("potion-stacking.max-stack-size",
                plugin.getPotionsConfig().getInt("max-stack-size", 64));
        return Math.max(1, Math.min(99, configured));
    }

    private void applyStackLimit(ItemStack item, int limit) {
        if (!isPotion(item)) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || (meta.hasMaxStackSize() && meta.getMaxStackSize() == limit)) return;
        meta.setMaxStackSize(limit);
        item.setItemMeta(meta);
    }

    private boolean isPotion(ItemStack item) {
        if (item == null || item.getType().isAir()) return false;
        Material type = item.getType();
        return type == Material.POTION || type == Material.SPLASH_POTION
                || type == Material.LINGERING_POTION;
    }
}
