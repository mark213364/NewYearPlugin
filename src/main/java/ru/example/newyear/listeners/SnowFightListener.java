package ru.example.newyear.listeners;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;
import ru.example.newyear.NewYearPlugin;

public class SnowFightListener implements Listener {
    private final NewYearPlugin plugin;

    public SnowFightListener(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!plugin.getSnowFightManager().isInArena(p)) return;

        ItemStack item = e.getItem();
        if (item != null && item.getType() == Material.SNOWBALL) {
            e.setCancelled(false);
            p.getInventory().addItem(new ItemStack(Material.SNOWBALL, 1));
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (!(e.getEntity() instanceof Snowball snowball)) return;
        if (!(e.getHitEntity() instanceof Player victim)) return;

        // Засчитываем очко стрелявшему
        if (snowball.getShooter() instanceof Player shooter) {
            plugin.getSnowFightManager().addHit(shooter, victim);
        }

        double h = plugin.getConfigManager().getConfig().getDouble("snow-fight.knockback.horizontal", 0.6);
        double v = plugin.getConfigManager().getConfig().getDouble("snow-fight.knockback.vertical", 0.35);

        Vector dir = victim.getLocation().toVector()
                .subtract(snowball.getLocation().toVector())
                .normalize()
                .multiply(h);
        dir.setY(v);
        victim.setVelocity(dir);
    }
}
