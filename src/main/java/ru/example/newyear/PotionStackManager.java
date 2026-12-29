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
 * Applies the configured stack size to every potion type, vanilla and custom.
 * Inventory normalization is event-driven to avoid racing Bukkit inventory transactions.
 */
public class PotionStackManager implements Listener {
    private final NewYearPlugin plugin;

    public PotionStackManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        // Inventory changes are normalized after Bukkit finishes the transaction.
    }

    public void stop() {
        // No repeating task: never modify inventories while players are moving items.
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) return;
        scheduleNormalize(player);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getWhoClicked() instanceof Player player) scheduleNormalize(player);
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getWhoClicked() instanceof Player player) scheduleNormalize(player);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreativeInventoryClick(InventoryCreativeEvent event) {
        if (!(event.getWhoClicked() instanceof Player player) || !stackingEnabled()) return;

        ItemStack cursor = event.getCursor();
        if (isPotion(cursor)) {
            applyStackLimit(cursor, configuredLimit());
            event.setCursor(cursor);
        }

        // Creative actions may place or clone the item after the click transaction.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || !stackingEnabled()) return;
            ItemStack carried = player.getItemOnCursor();
            if (isPotion(carried)) {
                applyStackLimit(carried, configuredLimit());
                player.setItemOnCursor(carried);
            }
            int limit = configuredLimit();
            normalize(player.getInventory(), limit);
        });
    }

    private void scheduleNormalize(Player player) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!stackingEnabled() || !player.isOnline()) return;
            int limit = configuredLimit();
            normalize(player.getInventory(), limit);
            normalize(player.getOpenInventory().getTopInventory(), limit);
        });
    }

    @EventHandler
    public void onPotionPickup(EntityPickupItemEvent event) {
        if (!stackingEnabled() || !(event.getEntity() instanceof Player player)) return;
        ItemStack item = event.getItem().getItemStack();
        if (!isPotion(item)) return;
        applyStackLimit(item, configuredLimit());
        event.getItem().setItemStack(item);
        scheduleNormalize(player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        scheduleNormalize(event.getPlayer());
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

    private void normalize(Inventory inventory, int limit) {
        for (int targetSlot = 0; targetSlot < inventory.getSize(); targetSlot++) {
            ItemStack target = inventory.getItem(targetSlot);
            if (target == null || !isPotion(target)) continue;
            target = target.clone();
            applyStackLimit(target, limit);

            for (int sourceSlot = targetSlot + 1;
                 sourceSlot < inventory.getSize() && target.getAmount() < limit;
                 sourceSlot++) {
                ItemStack source = inventory.getItem(sourceSlot);
                if (source == null || !isPotion(source)) continue;
                source = source.clone();
                applyStackLimit(source, limit);
                if (!target.isSimilar(source)) continue;

                int moved = Math.min(limit - target.getAmount(), source.getAmount());
                int remaining = source.getAmount() - moved;
                if (remaining == 0) {
                    inventory.setItem(sourceSlot, null);
                } else {
                    source.setAmount(remaining);
                    inventory.setItem(sourceSlot, source);
                }
                target.setAmount(target.getAmount() + moved);
            }
            inventory.setItem(targetSlot, target);
        }
    }

    private void applyStackLimit(ItemStack item, int limit) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || Objects.equals(meta.getMaxStackSize(), limit)) return;
        meta.setMaxStackSize(limit);
        item.setItemMeta(meta);
    }

    private boolean isPotion(ItemStack item) {
        Material type = item.getType();
        return type == Material.POTION || type == Material.SPLASH_POTION
                || type == Material.LINGERING_POTION;
    }
}
