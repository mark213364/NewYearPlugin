package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import ru.example.newyear.NewYearPlugin;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class GoldenRouletteGUI {
    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<UUID, BukkitTask> spins = new HashMap<>();
    private final Map<UUID, Inventory> spinInventories = new HashMap<>();
    private final Material[] rewards = {Material.NETHERITE_INGOT, Material.DIAMOND_BLOCK,
            Material.ENCHANTED_GOLDEN_APPLE, Material.TRIDENT, Material.NETHER_STAR,
            Material.TOTEM_OF_UNDYING, Material.DIAMOND, Material.EMERALD_BLOCK};

    public GoldenRouletteGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, "§6✦ Золотая рулетка ✦");
        inventories.add(inv);
        ItemStack info = new ItemStack(Material.GOLD_BLOCK);
        ItemMeta meta = info.getItemMeta();
        meta.setDisplayName("§6§lЗолотой подарок");
        meta.setLore(List.of("§7Нажмите, чтобы испытать удачу.", "§eРедкие награды ждут вас!"));
        info.setItemMeta(meta);
        inv.setItem(13, info);
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName("§eНазад в хаб");
        back.setItemMeta(backMeta);
        inv.setItem(22, back);
        player.openInventory(inv);
    }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    public void click(Player player) {
        if (spins.containsKey(player.getUniqueId())) return;
        if (!plugin.getGoldenGiftManager().takeGift(player)) {
            player.sendMessage("§cУ вас нет золотого подарка.");
            return;
        }
        Inventory inv = player.getOpenInventory().getTopInventory();
        if (!isInventory(inv)) {
            inv = Bukkit.createInventory(null, 27, "§6✦ Золотая рулетка ✦");
            inventories.add(inv);
            player.openInventory(inv);
        }
        final Inventory rollingInventory = inv;
        final int[] step = {0};
        final Material[] selected = {rewards[0]};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            step[0]++;
            selected[0] = rollReward();
            ItemStack icon = new ItemStack(selected[0]);
            ItemMeta meta = icon.getItemMeta();
            meta.setDisplayName("§e" + selected[0].name());
            icon.setItemMeta(meta);
            rollingInventory.setItem(13, icon);
            if (step[0] >= 22) {
                BukkitTask current = spins.remove(player.getUniqueId());
                spinInventories.remove(player.getUniqueId());
                if (current != null) current.cancel();
                giveReward(player, selected[0]);
                player.sendTitle("§6ЗОЛОТАЯ РУЛЕТКА", "§eВаша награда: " + selected[0].name(), 5, 50, 15);
                player.playSound(player.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }, 0L, 3L);
        spins.put(player.getUniqueId(), task);
        spinInventories.put(player.getUniqueId(), rollingInventory);
    }

    private Material rollReward() {
        int roll = ThreadLocalRandom.current().nextInt(100);
        if (roll < 5) return Material.NETHER_STAR;
        if (roll < 13) return Material.TRIDENT;
        if (roll < 25) return Material.NETHERITE_INGOT;
        if (roll < 38) return Material.ENCHANTED_GOLDEN_APPLE;
        if (roll < 53) return Material.DIAMOND_BLOCK;
        if (roll < 68) return Material.TOTEM_OF_UNDYING;
        if (roll < 83) return Material.EMERALD_BLOCK;
        return Material.DIAMOND;
    }

    private void giveReward(Player player, Material reward) {
        int amount = reward == Material.DIAMOND ? 16 : reward == Material.NETHERITE_INGOT ? 2 : 1;
        ItemStack item = new ItemStack(reward, amount);
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        left.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }

    public void stopAll() {
        for (Player player : Bukkit.getOnlinePlayers()) stop(player);
    }

    public void stop(Player player) {
        BukkitTask task = spins.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
            if (player.isOnline()) {
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(plugin.getGoldenGiftManager().createGift());
                leftovers.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
                player.sendMessage("§eРулетка отменена — золотой подарок возвращён.");
            }
        }
        spinInventories.remove(player.getUniqueId());
    }
}