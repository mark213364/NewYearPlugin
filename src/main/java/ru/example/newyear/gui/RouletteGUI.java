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
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public class RouletteGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;
    private final Set<Inventory> openInventories = Collections.newSetFromMap(new WeakHashMap<>());

    public RouletteGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings().getString("roulette.title", "&6Рулетка подарков"));
        int configuredSize = plugin.getConfigManager().getSettings().getInt("roulette.size", 27);
        this.size = configuredSize >= 27 && configuredSize <= 54 && configuredSize % 9 == 0 ? configuredSize : 27;
    }

    public void open(Player p, int spins) {
        Inventory inv = Bukkit.createInventory(null, size, title);
        openInventories.add(inv);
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
        if (slots.size() < 3 || slots.stream().anyMatch(slot -> slot < 0 || slot >= inv.getSize())
                || slots.stream().distinct().count() != slots.size()) {
            slots = List.of(10, 11, 12, 13, 14, 15, 16);
        }

        int delay = Math.max(1, plugin.getConfigManager().getSettings().getInt("roulette.spin-delay", 2));
        int steps = Math.max(1, plugin.getConfigManager().getSettings().getInt("roulette.spin-steps", 20));

        List<RouletteManager.Reward> allRewards = plugin.getRouletteManager().getRewards();
        if (allRewards.isEmpty()) {
            allRewards = List.of(plugin.getRouletteManager().pickReward());
        }

        RouletteManager.Reward finalReward = plugin.getRouletteManager().pickReward();
        ItemStack finalItem = finalReward.toItem();

        final List<RouletteManager.Reward> rewards = allRewards;
        final List<Integer> finalSlots = slots;

        int n = finalSlots.size();
        int centerIndex = n / 2;

        // Находим индекс выигрышной награды в списке
        int rewardIndex = 0;
        for (int i = 0; i < rewards.size(); i++) {
            if (rewards.get(i).id.equals(finalReward.id)) {
                rewardIndex = i;
                break;
            }
        }

        // Рассчитываем, сколько шагов нужно, чтобы нужный предмет оказался в центре
        // при финальном shift (учитываем прокрутку по кругу)
        int extraSteps = (rewardIndex - centerIndex - (steps % rewards.size())) % rewards.size();
        if (extraSteps < 0) extraSteps += rewards.size();
        final int totalSteps = steps + extraSteps;

        new BukkitRunnable() {
            int step = 0;
            int shift = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.getOpenInventory().getTopInventory() != inv) {
                    cancel();
                    return;
                }
                // Заполняем слоты видимой частью ленты
                for (int i = 0; i < n; i++) {
                    int index = (shift + i) % rewards.size();
                    inv.setItem(finalSlots.get(i), rewards.get(index).toItem());
                }

                if (step >= totalSteps) {
                    // В центре уже должен быть finalReward благодаря расчёту
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    p.sendMessage("§eВы выиграли: §6" + finalReward.material.name() + " x" + finalReward.amount);
                    p.getInventory().addItem(finalItem).values()
                            .forEach(leftover -> p.getWorld().dropItemNaturally(p.getLocation(), leftover));

                    // Ждём 3 секунды, затем закрываем
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            if (!p.isOnline() || p.getOpenInventory().getTopInventory() != inv) return;
                            if (spinsLeft > 1) {
                                p.closeInventory();
                                open(p, spinsLeft - 1);
                            } else {
                                p.closeInventory();
                            }
                        }
                    }.runTaskLater(plugin, 60L);

                    cancel();
                    return;
                }

                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, 1f);
                shift++;
                step++;
            }
        }.runTaskTimer(plugin, 0, delay);
    }

    public boolean isRouletteInventory(Inventory inventory) {
        return openInventories.contains(inventory);
    }

    public String getTitle() { return title; }
}
