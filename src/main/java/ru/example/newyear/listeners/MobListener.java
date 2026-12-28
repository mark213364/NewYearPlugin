package ru.example.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.entity.Monster;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import ru.example.newyear.NewYearPlugin;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class MobListener implements Listener {
    private final NewYearPlugin plugin;
    private final Map<UUID, Long> lastDrop = new ConcurrentHashMap<>();

    public MobListener(NewYearPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        Player killer = e.getEntity().getKiller();
        if (killer == null) return;
        plugin.getProgressManager().addStat(killer, "kills", 1);
        if (plugin.getGrinchManager().isBoss(e.getEntity())) {
            plugin.getSnowCoinManager().rewardPlayer(killer, plugin.getSnowCoinManager().reward("bosses.grinch"), "победа над Гринчем");
            return;
        }
        if (plugin.getHolidayBossManager().isBoss(e.getEntity())) return;
        if (e.getEntity() instanceof Monster) {
            plugin.getSnowCoinManager().rewardPlayer(killer,
                    plugin.getSnowCoinManager().rewardMob(e.getEntity().getType().name()), "убийство моба");
        }

        var config = plugin.getConfigManager().getSettings();
        var legacy = plugin.getConfigManager().getConfig();
        var hostileMobs = config.getStringList("mob-drops.hostile-mobs");
        if (hostileMobs.isEmpty()) hostileMobs = legacy.getStringList("hostile-mobs");
        if (!hostileMobs.contains(e.getEntity().getType().name())) return;

        double chance = Math.max(0.0, Math.min(1.0,
                config.getDouble("mob-drops.chance", legacy.getDouble("drop-chance", 0.25))));
        if (ThreadLocalRandom.current().nextDouble() >= chance) return;

        long cooldownSeconds = Math.max(0L, config.getLong("mob-drops.cooldown-seconds", legacy.getLong("drop-cooldown", 0L)));
        long now = System.currentTimeMillis();
        UUID uuid = killer.getUniqueId();
        Long previous = lastDrop.get(uuid);
        if (cooldownSeconds > 0 && previous != null
                && now - previous < cooldownSeconds * 1000L) return;

        int min = Math.min(64, Math.max(0, config.getInt("mob-drops.amount.min", legacy.getInt("drop-amount.min", 1))));
        int max = Math.min(64, Math.max(min, config.getInt("mob-drops.amount.max", legacy.getInt("drop-amount.max", min))));
        if (max == 0) return;
        int amount = ThreadLocalRandom.current().nextInt(min, max + 1);
        for (int i = 0; i < amount; i++) e.getDrops().add(plugin.getGiftManager().createGift());
        if (amount > 0 && cooldownSeconds > 0) lastDrop.put(uuid, now);
    }
}
