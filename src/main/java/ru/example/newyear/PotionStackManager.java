package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

import java.util.Objects;

/**
 * Applies the configured stack size to every potion type, vanilla and custom.
 * Inventory normalization is event-driven to avoid racing Bukkit inventory transactions.
 */
public class PotionStackManager implements Listener {
    private final NewYearPlugin plugin;
    private BukkitTask normalizationTask;

    public PotionStackManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (normalizationTask != null) normalizationTask.cancel();
        normalizationTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!stackingEnabled()) return;
            int limit = configuredLimit();
            for (Player player : Bukkit.getOnlinePlayers()) {
                normalize(player.getInventory(), limit);
                if (player.getOpenInventory() != null) {
                    normalize(player.getOpenInventory().getTopInventory(), limit);
                }
            }
        }, 1L, 20L);
    }

    public void stop() {
        if (normalizationTask != null) {
            normalizationTask.cancel();
            normalizationTask = null;
        }
    }

    @EventHandler
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!stackingEnabled()) return;
        int limit = configuredLimit();
        normalize(event.getInventory(), limit);
        if (event.getPlayer() instanceof Player player) {
            normalize(player.getInventory(), limit);
        }
    }

    @EventHandler
    public void onPotionPickup(EntityPickupItemEvent event) {
        if (!stackingEnabled() || !(event.getEntity() instanceof Player)) return;
        ItemStack item = event.getItem().getItemStack();
        applyStackLimit(item, configuredLimit());
        event.getItem().setItemStack(item);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (stackingEnabled()) normalize(event.getPlayer().getInventory(), configuredLimit());
        });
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
        // First apply the stack limit to every potion already in this inventory.
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && isPotion(item)) {
                applyStackLimit(item, limit);
                inventory.setItem(slot, item);
            }
        }

        // Then merge matching potion stacks that were already sitting in separate slots.
        for (int targetSlot = 0; targetSlot < inventory.getSize(); targetSlot++) {
            ItemStack target = inventory.getItem(targetSlot);
            if (target == null || !isPotion(target) || target.getAmount() >= limit) continue;

            for (int sourceSlot = targetSlot + 1;
                 sourceSlot < inventory.getSize() && target.getAmount() < limit;
                 sourceSlot++) {
                ItemStack source = inventory.getItem(sourceSlot);
                if (source == null || !isPotion(source) || !target.isSimilar(source)) continue;

                int moved = Math.min(limit - target.getAmount(), source.getAmount());
                target.setAmount(target.getAmount() + moved);
                int remaining = source.getAmount() - moved;
                if (remaining <= 0) {
                    inventory.setItem(sourceSlot, null);
                } else {
                    source.setAmount(remaining);
                    inventory.setItem(sourceSlot, source);
                }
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
