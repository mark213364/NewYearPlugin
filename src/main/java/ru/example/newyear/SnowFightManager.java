package ru.example.newyear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

public class SnowFightManager {
    private final NewYearPlugin plugin;
    private BukkitTask startTask;
    private BukkitTask warnTask;
    private BukkitTask endTask;
    private long nextStartMillis = 0;
    private boolean active = false;

    public SnowFightManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();

        if (!plugin.getConfigManager().getConfig().getBoolean("snow-fight.enabled", true)) return;

        int interval = plugin.getConfigManager().getConfig().getInt("snow-fight.interval-minutes", 30);
        int warn = plugin.getConfigManager().getConfig().getInt("snow-fight.warn-minutes", 5);

        long intervalTicks = interval * 60L * 20L;
        long warnTicks = (interval - warn) * 60L * 20L;

        nextStartMillis = System.currentTimeMillis() + intervalTicks * 50L;

        startTask = Bukkit.getScheduler().runTaskTimer(plugin, this::announceStart, intervalTicks, intervalTicks);
        if (warn > 0) {
            warnTask = Bukkit.getScheduler().runTaskTimer(plugin, this::announceWarning, warnTicks, intervalTicks);
        }
    }

    public void stop() {
        if (startTask != null) { startTask.cancel(); startTask = null; }
        if (warnTask != null) { warnTask.cancel(); warnTask = null; }
        if (endTask != null) { endTask.cancel(); endTask = null; }
        active = false;
    }

    private void announceWarning() {
        int warn = plugin.getConfigManager().getConfig().getInt("snow-fight.warn-minutes", 5);
        Bukkit.broadcast(Component.text("❄ Снежный бой начнётся через " + warn + " минут!")
                .color(NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
    }

    private void announceStart() {
        active = true;
        nextStartMillis = System.currentTimeMillis() + plugin.getConfigManager().getConfig()
                .getInt("snow-fight.interval-minutes", 30) * 60L * 1000L;

        Component click = Component.text("[Клик!]")
                .color(NamedTextColor.GREEN)
                .decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false)
                .clickEvent(ClickEvent.runCommand("/newyear snow join"));

        Bukkit.broadcast(Component.text("❄ Снежный бой начался! ")
                .color(NamedTextColor.AQUA)
                .append(click)
                .append(Component.text(" — телепорт на арену").color(NamedTextColor.GRAY))
                .decoration(TextDecoration.ITALIC, false));

        int duration = plugin.getConfigManager().getConfig().getInt("snow-fight.duration-minutes", 4);
        endTask = Bukkit.getScheduler().runTaskLater(plugin, this::endEvent, duration * 60L * 20L);
    }

    private void endEvent() {
        active = false;
        Bukkit.broadcast(Component.text("❄ Снежный бой закончен!").color(NamedTextColor.RED)
                .decoration(TextDecoration.ITALIC, false));
    }

    public long getDelaySeconds() {
        if (nextStartMillis <= 0) return -1;
        long diff = nextStartMillis - System.currentTimeMillis();
        return Math.max(0, diff / 1000L);
    }

    public boolean isInArena(Player p) {
        String worldName = plugin.getConfigManager().getConfig().getString("snow-fight.world", "arena");
        return p.getWorld().getName().equalsIgnoreCase(worldName);
    }

    public void joinArena(Player p) {
        String worldName = plugin.getConfigManager().getConfig().getString("snow-fight.world", "arena");
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            p.sendMessage("§cМир арены не найден: " + worldName);
            return;
        }
        Location loc = world.getSpawnLocation();
        if (plugin.getConfigManager().getConfig().contains("snow-fight.spawn.x")) {
            loc = new Location(world,
                    plugin.getConfigManager().getConfig().getInt("snow-fight.spawn.x", 0),
                    plugin.getConfigManager().getConfig().getInt("snow-fight.spawn.y", 64),
                    plugin.getConfigManager().getConfig().getInt("snow-fight.spawn.z", 0));
        }
        p.teleport(loc);
        p.getInventory().addItem(new ItemStack(Material.SNOWBALL, 1));
        p.sendMessage("§aВы телепортированы на снежный бой!");
    }
}
