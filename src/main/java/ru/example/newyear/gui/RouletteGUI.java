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
        if (allRewards.isEmpty()) allRewards = List.of(finalReward);

        final List<RouletteManager.Reward> rewards = allRewards;
        final List<Integer> finalSlots = slots;

        // Показываем ВСЕ предметы в слотах сразу
        for (int i = 0; i < finalSlots.size() && i < rewards.size(); i++) {
            inv.setItem(finalSlots.get(i), rewards.get(i).toItem());
        }

        new BukkitRunnable() {
            int step = 0;

            @Override
            public void run() {
                if (step >= steps) {
                    // Останавливаемся: показываем выигрыш в первом слоте и подсвечиваем
                    int finalSlot = finalSlots.get(0);
                    inv.setItem(finalSlot, finalItem);

                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    p.sendMessage("§eВы выиграли: §6" + finalReward.material.name() + " x" + finalReward.amount);
                    p.getInventory().addItem(finalItem);

                    // Ждём 3 секунды (60 тиков), затем закрываем или запускаем следующий спин
                    new BukkitRunnable() {
                        @Override
                        public void run() {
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

                // Анимация: просто мигаем всеми слотами (подсвечиваем)
                // Можно менять только один слот, но чтобы «показывались все», оставляем все предметы и двигаем "указатель"
                int highlight = finalSlots.get(step % finalSlots.size());
                for (int s : finalSlots) {
                    // Подсвечиваем текущий слот (например, ставим такой же предмет, но с блеском)
                    // Проще: мигаем звуком и оставляем все предметы на месте
                }
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.5f, 1f);

                step++;
            }
        }.runTaskTimer(plugin, 0, delay);
    }

    public String getTitle() { return title; }
}
