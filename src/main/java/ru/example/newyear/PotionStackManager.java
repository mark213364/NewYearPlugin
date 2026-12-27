package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

public class PotionStackManager {
    private final NewYearPlugin plugin;
    private BukkitTask task;

    public PotionStackManager(NewYearPlugin plugin) { this.plugin = plugin; }

    public void start() {
        stop();
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!plugin.getConfigManager().getSettings().getBoolean("potion-stacking.enabled", true)) return;
            for (Player player : Bukkit.getOnlinePlayers()) normalize(player.getInventory());
        }, 1L, 40L);
    }

    public void stop() {
        if (task != null) { task.cancel(); task = null; }
    }

    private boolean isPotion(ItemStack item) {
        if (item == null) return false;
        Material type = item.getType();
        return type == Material.POTION || type == Material.SPLASH_POTION || type == Material.LINGERING_POTION;
    }

    private void normalize(PlayerInventory inventory) {
        ItemStack[] contents = inventory.getStorageContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (!isPotion(item)) continue;
            setStackLimit(item, Math.max(1, Math.min(99, plugin.getConfigManager().getSettings().getInt("potion-stacking.max-stack-size", 64))));
        }
        for (int i = 0; i < contents.length; i++) {
            ItemStack target = contents[i];
            if (!isPotion(target)) continue;
            for (int j = i + 1; j < contents.length; j++) {
                ItemStack source = contents[j];
                if (!isPotion(source) || !target.isSimilar(source) || target.getAmount() >= Math.max(1, Math.min(99, plugin.getConfigManager().getSettings().getInt("potion-stacking.max-stack-size", 64)))) continue;
                int moved = Math.min(Math.max(1, Math.min(99, plugin.getConfigManager().getSettings().getInt("potion-stacking.max-stack-size", 64))) - target.getAmount(), source.getAmount());
                target.setAmount(target.getAmount() + moved);
                int left = source.getAmount() - moved;
                if (left <= 0) contents[j] = null;
                else source.setAmount(left);
            }
        }
        inventory.setStorageContents(contents);
    }

    private void setStackLimit(ItemStack item, int limit) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null || java.util.Objects.equals(meta.getMaxStackSize(), limit)) return;
        meta.setMaxStackSize(limit);
        item.setItemMeta(meta);
    }
}
