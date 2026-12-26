package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import net.kyori.adventure.text.Component;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.RouletteManager;
import ru.example.newyear.util.ItemBuilder;
import ru.example.newyear.util.TextUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

public class RouletteGUI {
    private static final List<Integer> DEFAULT_ROW = List.of(10, 11, 12, 13, 14, 15, 16);
    private static final List<Integer> TRIPLE_ROWS = List.of(10, 19, 28);

    private final NewYearPlugin plugin;
    private final String title;
    private final int size;
    private final Set<Inventory> openInventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final java.util.Map<Inventory, SpinSession> activeSpins = new WeakHashMap<>();

    public RouletteGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings()
                .getString("roulette.title", "&6Рулетка подарков"));
        int configuredSize = plugin.getConfigManager().getSettings().getInt("roulette.size", 27);
        this.size = configuredSize >= 27 && configuredSize <= 54 && configuredSize % 9 == 0
                ? configuredSize : 27;
    }

    public void open(Player p, int spins, int refundAmount) {
        int count = Math.max(1, Math.min(3, spins));
        int inventorySize = count == 3 ? Math.max(45, size) : size;
        Inventory inv = Bukkit.createInventory(null, inventorySize, title);
        openInventories.add(inv);
        fillBorder(inv);
        p.openInventory(inv);
        startSpin(p, inv, count, Math.max(1, refundAmount));
    }

    private void fillBorder(Inventory inv) {
        ItemStack glass = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
        for (int i = 0; i < inv.getSize(); i++) inv.setItem(i, glass);
    }

    private void startSpin(Player player, Inventory inventory, int count, int refundAmount) {
        SpinSession session = new SpinSession(player, refundAmount);
        activeSpins.put(inventory, session);
        List<Integer> configured = plugin.getConfigManager().getSettings().getIntegerList("roulette.spin-slots");
        List<Integer> row = configured.size() >= 3
                && configured.stream().allMatch(slot -> slot >= 0 && slot < 27)
                && configured.stream().distinct().count() == configured.size()
                ? new ArrayList<>(configured) : new ArrayList<>(DEFAULT_ROW);
        List<Integer> rowStarts = count == 3 ? TRIPLE_ROWS : List.of(row.get(0));
        int delay = Math.max(1, plugin.getConfigManager().getSettings().getInt("roulette.spin-delay", 2));
        int steps = Math.max(1, Math.min(200, plugin.getConfigManager().getSettings().getInt("roulette.spin-steps", 20)));
        List<RouletteManager.Reward> available = plugin.getRouletteManager().getRewards();
        if (available.isEmpty()) available = List.of(plugin.getRouletteManager().pickReward());

        final List<RouletteManager.Reward> rewards = available;
        final List<Integer> laneStarts = count == 3 ? rowStarts : List.of(0);
        final int laneWidth = row.size();
        final int center = laneWidth / 2;
        final List<Lane> lanes = new ArrayList<>();

        for (int lane = 0; lane < count; lane++) {
            RouletteManager.Reward prize = plugin.getRouletteManager().pickReward();
            int rewardIndex = 0;
            for (int i = 0; i < rewards.size(); i++) {
                if (rewards.get(i).id.equals(prize.id)) {
                    rewardIndex = i;
                    break;
                }
            }
            int extra = (rewardIndex - center - (steps % rewards.size())) % rewards.size();
            if (extra < 0) extra += rewards.size();
            lanes.add(new Lane(prize, steps + extra, laneStarts.get(lane)));
        }

        session.task = new BukkitRunnable() {
            int step = 0;
            int shift = 0;

            @Override
            public void run() {
                if (!player.isOnline() || player.getOpenInventory().getTopInventory() != inventory) {
                    cancel();
                    refundInterruptedSpin(inventory, session);
                    return;
                }

                for (Lane lane : lanes) {
                    for (int i = 0; i < laneWidth; i++) {
                        int rewardIndex = (shift + i) % rewards.size();
                        inventory.setItem(lane.startSlot + (count == 3 ? i : row.get(i)), rewards.get(rewardIndex).toItem());
                    }
                    // На последнем кадре центральный слот каждой дорожки гарантированно показывает её приз.
                    if (step >= lane.totalSteps) {
                        inventory.setItem(lane.startSlot + (count == 3 ? center : row.get(center)), lane.prize.toItem());
                    }
                }

                boolean finished = lanes.stream().allMatch(lane -> step >= lane.totalSteps);
                if (finished) {
                    session.completed = true;
                    activeSpins.remove(inventory);
                    player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1f);
                    for (Lane lane : lanes) {
                        ItemStack prizeItem = lane.prize.toItem();
                        Component prizeName = prizeItem.getItemMeta() != null
                                && prizeItem.getItemMeta().displayName() != null
                                ? prizeItem.getItemMeta().displayName()
                                : Component.text(switch (lane.prize.material) {
                                    case DIAMOND -> "Алмазы";
                                    case IRON_INGOT -> "Железные слитки";
                                    case GOLD_INGOT -> "Золотые слитки";
                                    case NETHERITE_INGOT -> "Незеритовый слиток";
                                    default -> lane.prize.material.name().toLowerCase(java.util.Locale.ROOT)
                                            .replace('_', ' ');
                                });
                        player.sendMessage(Component.text("Вы выиграли: ")
                                .append(prizeName)
                                .append(Component.text(" x" + prizeItem.getAmount())));
                        player.getInventory().addItem(lane.prize.toItem()).values()
                                .forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
                    }
                    new BukkitRunnable() {
                        @Override
                        public void run() {
                            if (player.isOnline() && player.getOpenInventory().getTopInventory() == inventory) {
                                player.closeInventory();
                            }
                        }
                    }.runTaskLater(plugin, 60L);
                    cancel();
                    return;
                }

                player.playSound(player.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 0.35f, 1f);
                shift = (shift + 1) % rewards.size();
                step++;
            }
        }.runTaskTimer(plugin, 0L, delay);
    }

    public void handleClose(Player player, Inventory inventory) {
        refundInterruptedSpin(inventory, activeSpins.get(inventory));
    }

    private void refundInterruptedSpin(Inventory inventory, SpinSession session) {
        if (session == null || session.completed) return;
        session.completed = true;
        activeSpins.remove(inventory);
        if (session.task != null) session.task.cancel();
        if (!session.player.isOnline()) return;
        int left = session.refundAmount;
        while (left > 0) {
            ItemStack stack = plugin.getGiftManager().createGift();
            int amount = Math.min(left, stack.getMaxStackSize());
            stack.setAmount(amount);
            session.player.getInventory().addItem(stack).values()
                    .forEach(item -> session.player.getWorld()
                            .dropItemNaturally(session.player.getLocation(), item));
            left -= amount;
        }
        session.player.sendMessage("§eРулетка закрыта до завершения. Подарки возвращены.");
    }

    private static final class SpinSession {
        private final Player player;
        private final int refundAmount;
        private boolean completed;
        private BukkitTask task;
        private int taskId;

        private SpinSession(Player player, int refundAmount) {
            this.player = player;
            this.refundAmount = refundAmount;
        }
    }

    private static final class Lane {
        private final RouletteManager.Reward prize;
        private final int totalSteps;
        private final int startSlot;

        private Lane(RouletteManager.Reward prize, int totalSteps, int startSlot) {
            this.prize = prize;
            this.totalSteps = totalSteps;
            this.startSlot = startSlot;
        }
    }

    public boolean isRouletteInventory(Inventory inventory) {
        return openInventories.contains(inventory);
    }

    public String getTitle() {
        return title;
    }
}