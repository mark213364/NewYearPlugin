package ru.example.newyear.listeners;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.util.Vector;
import ru.example.newyear.NewYearPlugin;

public class SnowFightListener implements Listener {
    private final NewYearPlugin plugin;

    public SnowFightListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        plugin.getServer().getScheduler().runTask(plugin,
                () -> plugin.getSnowFightManager().handleJoin(event.getPlayer()));
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        plugin.getSnowFightManager().handleWorldChange(event.getPlayer());
    }

    // Возвращаем снежок только после фактического запуска снаряда.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSnowballLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) return;
        if (!(snowball.getShooter() instanceof Player player)) return;
        if (!plugin.getSnowFightManager().isInArena(player)) return;

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || !plugin.getSnowFightManager().isInArena(player)) return;
            player.getInventory().addItem(new org.bukkit.inventory.ItemStack(Material.SNOWBALL, 1))
                    .values().forEach(leftover -> player.getWorld()
                            .dropItemNaturally(player.getLocation(), leftover));
        });
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) return;
        if (!(event.getHitEntity() instanceof Player victim)) return;
        if (!(snowball.getShooter() instanceof Player shooter)) return;

        if (!plugin.getSnowFightManager().isActive()
                || !plugin.getSnowFightManager().isInArena(shooter)
                || !plugin.getSnowFightManager().isInArena(victim)
                || shooter.getUniqueId().equals(victim.getUniqueId())) return;

        plugin.getSnowFightManager().addHit(shooter, victim);
        plugin.getProgressManager().addStat(shooter, "snow_hits", 1);

        double horizontal = plugin.getConfigManager().getConfig()
                .getDouble("snow-fight.knockback.horizontal", 0.6);
        double vertical = plugin.getConfigManager().getConfig()
                .getDouble("snow-fight.knockback.vertical", 0.35);
        Vector direction = victim.getLocation().toVector().subtract(shooter.getLocation().toVector());
        if (direction.lengthSquared() > 0) {
            direction.normalize().multiply(horizontal).setY(vertical);
            victim.setVelocity(direction);
        }
    }
}