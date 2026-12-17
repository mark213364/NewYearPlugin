package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.RouletteManager;
import ru.example.newyear.util.ItemBuilder;
import ru.example.newyear.util.TextUtil;

import java.util.List;

public class RouletteGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;

    public RouletteGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings().getString("roulette.title", "&6Рулетка подарков"));
        this.size = plugin.getConfigManager().getSettings().getInt("roulette.size", 27);
    }

    public void open(Player p, int spins) {
        Inventory inv = Bukkit.createInventory(null, size, title);
        fillBorder(inv);
        p.openInventory(inv);
        startSpin(p, inv, spins);
    }

    private void fillBorder(Inventory inv) {
        ItemStack glass = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, glass);
    }

    private void startSpin(Player p, Inventory inv, int spinsLeft) {
        List<Integer> slots = plugin.getConfigManager().getSettings().getIntegerList("roulette.spin-slots");
        if (slots.isEmpty()) slots = List.of(10, 11, 12, 13, 14, 15, 16);

        int delay = plugin.getConfigManager().getSettings().getInt("roulette.spin-delay", 2);
        int steps = plugin.getConfigManager().getSettings().getInt("roulette.spin-steps", 20);

        RouletteManager.Reward finalReward = plugin.getRouletteManager().pickReward();
        ItemStack finalItem = finalReward.toItem();

        List<RouletteManager.Reward> allRewards = plugin.getRouletteManager().getRewards();
        if (allRewards.isEmpty()) {
            allRewards = List.of(finalReward);
        }

        final List<RouletteManager.Reward> rewards = allRewards;
        final List<Integer> finalSlots = slots;

        new BukkitRunnable() {
            int step = 0;
            int currentSlot = 0;

            @Override
            public void run() {
                if (step >= steps) {
                    int finalSlot = finalSlots.get(currentSlot % finalSlots.size());
                    inv.setItem(finalSlot, finalItem);
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    p.sendMessage("§eВы выиграли: §6" + finalReward.material.name() + " x" + finalReward.amount);
                    p.getInventory().addItem(finalItem);

                    if (spinsLeft > 1) {
                        p.closeInventory();
                        open(p, spinsLeft - 1);
                    } else {
                        p.closeInventory();
                    }
                    cancel();
                    return;
                }

                for (int s : finalSlots) inv.setItem(s, null);

                RouletteManager.Reward randomReward = rewards.get((int) (Math.random() * rewards.size()));
                int slot = finalSlots.get(currentSlot % finalSlots.size());
                inv.setItem(slot, randomReward.toItem());

                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, 1f);

                currentSlot++;
                step++;
            }
        }.runTaskTimer(plugin, 0, delay);
    }

    public String getTitle() { return title; }
}
