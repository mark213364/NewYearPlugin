package ru.example.newyear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public class SnowFightManager {
    private final NewYearPlugin plugin;
    private BukkitTask timerTask;

    public SnowFightManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        if (!plugin.getConfigManager().getConfig().getBoolean("snow-fight.enabled", true)) return;

        int interval = plugin.getConfigManager().getConfig().getInt("snow-fight.interval-minutes", 30);
        int warn = plugin.getConfigManager().getConfig().getInt("snow-fight.warn-minutes", 5);

        // Планируем цикл
        timerTask = new BukkitRunnable() {
            @Override
            public void run() {
                // Предупреждение за N минут
                if (warn > 0) {
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        announceWarning();
                    }, (interval - warn) * 60L * 20L);
                }

                // Старт боя
                announceStart();
            }
        }.runTaskTimer(plugin, interval * 60L * 20L, interval * 60L * 20L);
    }

    public void stop() {
        if (timerTask != null) {
            timerTask.cancel();
        }
    }

    private void announceWarning() {
        Component msg = Component.text("❄ Снежный бой начнётся через ")
                .color(NamedTextColor.AQUA)
                .append(Component.text(plugin.getConfigManager().getConfig().getInt("snow-fight.warn-minutes", 5) + " минут!")
                        .color(NamedTextColor.YELLOW))
                .decoration(TextDecoration.ITALIC, false);

        Bukkit.broadcast(msg);
    }

    private void announceStart() {
        Component click = Component.text("[Клик!]")
                .color(NamedTextColor.GREEN)
                .decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false)
                .clickEvent(net.kyori.adventure.text.event.ClickEvent.runCommand("/newyear snow join"));

        Component msg = Component.text("❄ Снежный бой начался! ")
                .color(NamedTextColor.AQUA)
                .append(click)
                .append(Component.text(" — телепорт на арену").color(NamedTextColor.GRAY))
                .decoration(TextDecoration.ITALIC, false);

        Bukkit.broadcast(msg);
    }

    public void joinArena(Player p) {
        String worldName = plugin.getConfigManager().getConfig().getString("snow-fight.world", "snowarena");
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            p.sendMessage("§cМир арены не найден: " + worldName);
            return;
        }

        Location loc = world.getSpawnLocation();
        int x = plugin.getConfigManager().getConfig().getInt("snow-fight.spawn.x", 0);
        int y = plugin.getConfigManager().getConfig().getInt("snow-fight.spawn.y", 64);
        int z = plugin.getConfigManager().getConfig().getInt("snow-fight.spawn.z", 0);

        // Если координаты заданы явно — используем их, иначе spawn мира
        if (plugin.getConfigManager().getConfig().contains("snow-fight.spawn.x")) {
            loc = new Location(world, x, y, z);
        }

        p.teleport(loc);
        p.sendMessage("§aВы телепортированы на снежный бой!");
    }
}
