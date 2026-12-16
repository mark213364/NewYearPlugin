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

import java.util.Random;

public class PresentListener implements Listener {

    private final NewYearPlugin plugin;
    private final Random random = new Random();

    public PresentListener(NewYearPlugin plugin) {
        this.plugin = plugin;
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
        if (event.getInventory().getHolder() instanceof PresentMenu) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) return;
            if (event.getClickedInventory() == null) return;

            ItemStack clicked = event.getCurrentItem();
            if (clicked == null) return;

            if (event.getSlot() == 13) {
                if (countPresents(player) == 0) {
                    player.sendMessage("§cУ вас нет подарков!");
                    return;
                }
                removePresents(player, 1);
                plugin.addGlobalSaved(1);
                if (plugin.getGlobalSaved() % 20 == 0) {
                    // TODO: поставить подарок под ёлкой
                }
                RewardMenu rewardMenu = new RewardMenu(plugin, player);
                player.openInventory(rewardMenu.getInventory());
                player.sendMessage("§aПодарок сдан! Выбери награду.");
            }
            return;
        }

        if (event.getInventory().getHolder() instanceof RewardMenu) {
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) return;
            if (event.getClickedInventory() == null) return;

            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) return;

            player.getInventory().addItem(clicked.clone());
            player.sendMessage("§aНаграда получена!");
            player.closeInventory();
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
