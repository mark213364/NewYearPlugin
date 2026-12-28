package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.Objects;

/**
 * Applies potion stack-size metadata without periodically replacing a player's
 * entire inventory. Rewriting storage contents while a container click is being
 * processed can race Bukkit's inventory transaction and cause item loss/duplication.
 */
public class PotionStackManager implements Listener {
    private final NewYearPlugin plugin;

    public PotionStackManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        // Inventory updates are event-driven; never rewrite inventories on a timer.
    }

    public void stop() {
        // No repeating task.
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
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || !isPotion(item) || !plugin.getPotionManager().isCustomPotion(item)) continue;

            ItemMeta meta = item.getItemMeta();
            if (meta == null || Objects.equals(meta.getMaxStackSize(), limit)) continue;

            meta.setMaxStackSize(limit);
            item.setItemMeta(meta);
            inventory.setItem(slot, item);
        }
    }

    private boolean isPotion(ItemStack item) {
        Material type = item.getType();
        return type == Material.POTION || type == Material.SPLASH_POTION
                || type == Material.LINGERING_POTION;
    }
}
