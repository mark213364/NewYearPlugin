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

import java.util.Objects;

/**
 * Sets the configured maximum stack size on potion items.
 * It deliberately never moves items between slots: Bukkit/Paper owns inventory transactions.
 */
public class PotionStackManager implements Listener {
    private final NewYearPlugin plugin;

    public PotionStackManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        // Stack limits are applied when potion items enter or change in an inventory.
    }

    public void stop() {
        // No repeating task.
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            scheduleApply(player);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) {
            applyToItem(event.getCurrentItem());
            applyToItem(event.getCursor());
            scheduleApply(player);
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !stackingEnabled()) return;

        int limit = configuredLimit();
        for (ItemStack item : event.getNewItems().values()) {
            applyStackLimit(item, limit);
        }
        applyStackLimit(event.getCursor(), limit);
        scheduleApply(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreativeInventoryClick(InventoryCreativeEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !stackingEnabled()) return;

        int limit = configuredLimit();

        // Creative inventory packets may provide the new stack as the cursor or slot item.
        ItemStack cursor = event.getCursor();
        if (isPotion(cursor)) {
            applyStackLimit(cursor, limit);
            event.setCursor(cursor);
        }

        ItemStack current = event.getCurrentItem();
        if (isPotion(current)) {
            applyStackLimit(current, limit);
            event.setCurrentItem(current);
        }

        scheduleApply(player);
    }

    private void scheduleApply(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!stackingEnabled() || !player.isOnline()) return;
            int limit = configuredLimit();
            applyToInventory(player.getInventory(), limit);
            applyToInventory(player.getOpenInventory().getTopInventory(), limit);
            ItemStack cursor = player.getItemOnCursor();
            if (isPotion(cursor)) {
                applyStackLimit(cursor, limit);
                player.setItemOnCursor(cursor);
            }
        });
    }

    @EventHandler
    public void onPotionPickup(EntityPickupItemEvent event) {
        if (!stackingEnabled() || !(event.getEntity() instanceof Player player)) return;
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

    private boolean stackingEnabled() {
        return plugin.getConfigManager().getSettings().getBoolean("potion-stacking.enabled",
                plugin.getPotionsConfig().getBoolean("enabled", true));
    }

    private int configuredLimit() {
        int configured = plugin.getConfigManager().getSettings().getInt("potion-stacking.max-stack-size",
                plugin.getPotionsConfig().getInt("max-stack-size", 64));
        return Math.max(1, Math.min(99, configured));
    }

    private void applyToInventory(Inventory inventory, int limit) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (!isPotion(item)) continue;
            ItemStack updated = item.clone();
            applyStackLimit(updated, limit);
            if (!Objects.equals(item.getItemMeta(), updated.getItemMeta())) {
                inventory.setItem(slot, updated);
            }
        }
    }

    private void applyToItem(ItemStack item) {
        if (stackingEnabled() && isPotion(item)) {
            applyStackLimit(item, configuredLimit());
        }
    }

    private void applyStackLimit(ItemStack item, int limit) {
        if (!isPotion(item)) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || Objects.equals(meta.getMaxStackSize(), limit)) return;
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
