package ru.example.newyear.listeners;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.event.block.Action;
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
        // При выходе с арены вернуть исходный scoreboard, при входе — показать
        // таблицу, только если снежный бой сейчас активен.
        plugin.getSnowFightManager().updateSidebar();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Player player = e.getPlayer();
        if (!plugin.getSnowFightManager().isInArena(player)) return;
        ItemStack item = e.getItem();
        if (item == null || item.getType() != Material.SNOWBALL) return;

        // Снежок возвращается после обработки броска, а не при любом клике/для обеих рук.
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && plugin.getSnowFightManager().isInArena(player)) {
                player.getInventory().addItem(new ItemStack(Material.SNOWBALL, 1))
                        .values().forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
            }
        });
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Snowball snowball)) return;
        if (!(e.getHitEntity() instanceof Player victim)) return;
        if (!(snowball.getShooter() instanceof Player shooter)) return;

        if (!plugin.getSnowFightManager().isActive()
                || !plugin.getSnowFightManager().isInArena(shooter)
                || !plugin.getSnowFightManager().isInArena(victim)
                || shooter.getUniqueId().equals(victim.getUniqueId())) return;

        plugin.getSnowFightManager().addHit(shooter, victim);

        double horizontal = plugin.getConfigManager().getConfig().getDouble("snow-fight.knockback.horizontal", 0.6);
        double vertical = plugin.getConfigManager().getConfig().getDouble("snow-fight.knockback.vertical", 0.35);
        Vector direction = victim.getLocation().toVector().subtract(shooter.getLocation().toVector());
        if (direction.lengthSquared() > 0) {
            direction.normalize().multiply(horizontal).setY(vertical);
            victim.setVelocity(direction);
        }
    }
}
