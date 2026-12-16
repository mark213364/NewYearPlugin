package ru.example.newyear;

import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class PresentListener implements Listener {

    private final NewYearPlugin plugin;
    private final Map<UUID, Boolean> stackMode = new HashMap<>();
    private final Random random = new Random();

    public PresentListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isStackMode(Player player) {
        return stackMode.getOrDefault(player.getUniqueId(), false);
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        if (event.getEntity().getKiller() == null) return;
        if (random.nextInt(100) < 25) {
            event.getDrops().add(plugin.getPresentManager().createPresent());
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!event.getAction().isRightClick()) return;
        ItemStack item = event.getItem();
        if (item == null || !item.hasItemMeta()) return;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        if ("Мешок Санты".equals(name)) {
            event.setCancelled(true);
            PresentMenu menu = new PresentMenu(plugin, event.getPlayer());
            event.getPlayer().openInventory(menu.getInventory());
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof PresentMenu)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getClickedInventory() == null) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) return;

        // ПКМ по голове — переключить режим
        if (event.getSlot() == 13 && event.isRightClick()) {
            boolean current = stackMode.getOrDefault(player.getUniqueId(), false);
            stackMode.put(player.getUniqueId(), !current);
            player.sendMessage("§eРежим сдачи: " + (!current ? "§cСТАК" : "§a1 шт."));
            PresentMenu menu = new PresentMenu(plugin, player);
            player.openInventory(menu.getInventory());
            return;
        }

        // ЛКМ по голове — сдать
        if (event.getSlot() == 13 && event.isLeftClick()) {
            boolean stack = stackMode.getOrDefault(player.getUniqueId(), false);
            int count = countPresents(player);
            if (count == 0) {
                player.sendMessage("§cУ вас нет подарков!");
                return;
            }
            int toSell = stack ? Math.min(64, count) : 1;
            removePresents(player, toSell);
            for (int i = 0; i < toSell; i++) {
                plugin.addGlobalSaved(1);
                player.getInventory().addItem(new ItemStack(Material.DIAMOND, 8));
                if (plugin.getGlobalSaved() % 20 == 0) {
                    // TODO: поставить подарок под ёлкой (координаты впишете позже)
                }
            }
            player.sendMessage("§aСдано " + toSell + " подарков!");
        }
    }

    private int countPresents(Player player) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (plugin.getPresentManager().isPresent(item)) count += item.getAmount();
        }
        return count;
    }

    private void removePresents(Player player, int amount) {
        for (ItemStack item : player.getInventory().getContents()) {
            if (plugin.getPresentManager().isPresent(item)) {
                int take = Math.min(amount, item.getAmount());
                item.setAmount(item.getAmount() - take);
                amount -= take;
                if (amount <= 0) break;
            }
        }
    }
}
