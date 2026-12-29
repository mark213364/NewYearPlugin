package ru.example.newyear.listeners;

import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

/**
 * PvP combat tag: commands are blocked for 15 seconds after player-vs-player damage.
 * Disconnecting while tagged causes a normal player death so the inventory is dropped.
 */
public final class CombatTagListener implements Listener {
    private static final long COMBAT_TAG_MILLIS = 15_000L;
    private static final String BYPASS_PERMISSION = "newyear.combat.bypass";

    private final Map<UUID, Long> taggedUntil = new ConcurrentHashMap<>();
    private final Set<UUID> forcedDropDeaths = ConcurrentHashMap.newKeySet();

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = resolvePlayer(event.getDamager());
        if (attacker == null || attacker.getUniqueId().equals(victim.getUniqueId())) return;

        long expiry = System.currentTimeMillis() + COMBAT_TAG_MILLIS;
        taggedUntil.put(attacker.getUniqueId(), expiry);
        taggedUntil.put(victim.getUniqueId(), expiry);
        attacker.sendActionBar("§c⚔ Вы в бою! Команды заблокированы на 15 секунд.");
        victim.sendActionBar("§c⚔ Вы в бою! Команды заблокированы на 15 секунд.");
    }

    private Player resolvePlayer(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            if (shooter instanceof Player player) return player;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission(BYPASS_PERMISSION)) return;
        long remaining = remainingMillis(player.getUniqueId());
        if (remaining <= 0) {
            taggedUntil.remove(player.getUniqueId());
            return;
        }
        event.setCancelled(true);
        long seconds = (remaining + 999L) / 1000L;
        player.sendMessage("§c⚔ Нельзя использовать команды во время PvP! Подождите §f" + seconds + " сек.");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onCombatLogout(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission(BYPASS_PERMISSION) || remainingMillis(player.getUniqueId()) <= 0) {
            taggedUntil.remove(player.getUniqueId());
            return;
        }

        // Trigger Bukkit's regular death flow while the player is still online,
        // allowing PlayerDeathEvent and the server's item-drop handling to run.
        forcedDropDeaths.add(player.getUniqueId());
        player.setHealth(0.0);
        taggedUntil.remove(player.getUniqueId());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        UUID playerId = event.getEntity().getUniqueId();
        taggedUntil.remove(playerId);
        if (!forcedDropDeaths.remove(playerId)) return;

        // Enforce item drops for combat logout even if keepInventory is enabled.
        if (event.getKeepInventory()) {
            for (org.bukkit.inventory.ItemStack item : event.getEntity().getInventory().getContents()) {
                if (item != null && !item.getType().isAir()) event.getDrops().add(item.clone());
            }
            for (org.bukkit.inventory.ItemStack item : event.getEntity().getInventory().getArmorContents()) {
                if (item != null && !item.getType().isAir()) event.getDrops().add(item.clone());
            }
            org.bukkit.inventory.ItemStack offhand = event.getEntity().getInventory().getItemInOffHand();
            if (offhand != null && !offhand.getType().isAir()) event.getDrops().add(offhand.clone());
        }
        event.setKeepInventory(false);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // A quit/death or server restart must never leave a stale combat tag.
        taggedUntil.remove(event.getPlayer().getUniqueId());
    }

    private long remainingMillis(UUID playerId) {
        Long expiry = taggedUntil.get(playerId);
        return expiry == null ? 0L : Math.max(0L, expiry - System.currentTimeMillis());
    }
}
