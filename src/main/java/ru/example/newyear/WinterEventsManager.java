package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class WinterEventsManager {
    private final NewYearPlugin plugin;
    private BukkitTask task;

    public WinterEventsManager(NewYearPlugin plugin) { this.plugin = plugin; }

    public void start() {
        stop();
        var settings = plugin.getConfigManager().getSettings();
        if (!settings.getBoolean("winter-events.enabled", true)) return;
        long first = Math.max(1L, settings.getLong("winter-events.first-delay-minutes", 10L)) * 60L * 20L;
        long interval = Math.max(5L, settings.getLong("winter-events.interval-minutes", 45L)) * 60L * 20L;
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::runRandomEvent, first, interval);
        plugin.getLogger().info("Случайные зимние события запланированы.");
    }

    public void stop() {
        if (task != null) { task.cancel(); task = null; }
    }

    public void runRandomEvent() {
        List<Player> players = Bukkit.getOnlinePlayers().stream().toList();
        if (players.isEmpty()) return;
        String[] events = {"frost_blessing", "gift_rain", "winter_luck"};
        String selected = events[ThreadLocalRandom.current().nextInt(events.length)];
        int duration = Math.max(30, plugin.getConfigManager().getSettings()
                .getInt("winter-events.effect-duration-seconds", 300));
        switch (selected) {
            case "frost_blessing" -> {
                Bukkit.broadcastMessage("§b❄ §fСнежное благословение! Все игроки получили зимнюю защиту на §b" + duration / 60 + " мин.");
                for (Player player : players) {
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, duration * 20, 0, true, false, true));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, duration * 20, 0, true, false, true));
                    recordParticipation(player);
                }
            }
            case "gift_rain" -> {
                Bukkit.broadcastMessage("§6✦ §eЗолотой снегопад! Каждый игрок получил праздничный подарок.");
                for (Player player : players) {
                    give(player, plugin.getGiftManager().createGift());
                    recordParticipation(player);
                }
            }
            default -> {
                int emeralds = Math.max(1, plugin.getConfigManager().getSettings().getInt("winter-events.winter-luck-emeralds", 3));
                int bottles = Math.max(0, plugin.getConfigManager().getSettings().getInt("winter-events.winter-luck-experience-bottles", 4));
                Bukkit.broadcastMessage("§d✧ §fМорозная удача! Всем игрокам начислена праздничная награда.");
                for (Player player : players) {
                    give(player, new ItemStack(Material.EMERALD, emeralds));
                    if (bottles > 0) give(player, new ItemStack(Material.EXPERIENCE_BOTTLE, bottles));
                    recordParticipation(player);
                }
            }
        }
    }

    private void recordParticipation(Player player) {
        plugin.getProgressManager().addStat(player, "winter_events", 1);
    }

    private void give(Player player, ItemStack item) {
        var leftovers = player.getInventory().addItem(item);
        leftovers.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }
}
