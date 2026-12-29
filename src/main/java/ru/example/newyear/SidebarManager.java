package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class SidebarManager implements Listener {
    private final NewYearPlugin plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private BukkitTask task;

    public SidebarManager(NewYearPlugin plugin) { this.plugin = plugin; }

    public void start() {
        for (Player player : Bukkit.getOnlinePlayers()) update(player);
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> Bukkit.getOnlinePlayers().forEach(this::update), 40L, 40L);
    }

    public void stop() { if (task != null) task.cancel(); }

    public void update(Player player) {
        Scoreboard board = boards.computeIfAbsent(player.getUniqueId(), id -> Bukkit.getScoreboardManager().getNewScoreboard());
        Objective objective = board.getObjective("snowprofile");
        if (objective == null) objective = board.registerNewObjective("snowprofile", "dummy", ChatColor.AQUA + "" + ChatColor.BOLD + "❄ NEW YEAR ❄");
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (String entry : new java.util.HashSet<>(board.getEntries())) board.resetScores(entry);
        UUID id = player.getUniqueId();
        int kills = plugin.getProgressManager().getStat(id, "kills");
        int deaths = plugin.getProgressManager().getStat(id, "deaths");
        int prestige = plugin.getProgressManager().getPrestige(id);
        long coins = plugin.getSnowCoinManager().getBalance(id);
        boolean premium = plugin.getNewYearPassManager().isPremium(id);
        String[] lines = {
                ChatColor.GRAY + "Игрок: " + ChatColor.WHITE + player.getName(),
                ChatColor.GRAY + "К/Д: " + ChatColor.WHITE + kills + "/" + deaths,
                ChatColor.AQUA + "❄ " + String.format("%,d", coins),
                ChatColor.GRAY + "Престиж: " + ChatColor.LIGHT_PURPLE + prestige,
                ChatColor.GRAY + "Пасс: " + (premium ? ChatColor.GOLD + "Premium" : ChatColor.GREEN + "Free")
        };
        int score = lines.length;
        for (String line : lines) objective.getScore(line).setScore(score--);
        player.setScoreboard(board);
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) { Bukkit.getScheduler().runTaskLater(plugin, () -> update(event.getPlayer()), 2L); }
    @EventHandler public void onQuit(PlayerQuitEvent event) { boards.remove(event.getPlayer().getUniqueId()); }
    @EventHandler public void onEntityDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player killer = victim.getKiller();
        if (killer != null) {
            plugin.getProgressManager().addStat(killer, "kills", 1);
            Bukkit.getScheduler().runTaskLater(plugin, () -> update(killer), 2L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> update(victim), 2L);
    }

    @EventHandler public void onDeath(PlayerDeathEvent event) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> update(event.getEntity()), 2L);
    }
}
