package ru.example.newyear.listeners;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import ru.example.newyear.NewYearPlugin;

public class MobListener implements Listener {
    private final NewYearPlugin plugin;

    public MobListener(NewYearPlugin plugin) { this.plugin = plugin; }

    @EventHandler
    public void onDeath(EntityDeathEvent e) {
        if (e.getEntity().getKiller() == null) return;
        String type = e.getEntity().getType().name();
        if (!plugin.getConfigManager().getConfig().getStringList("hostile-mobs").contains(type)) return;
        double chance = plugin.getConfigManager().getConfig().getDouble("drop-chance", 0.25);
        if (Math.random() <= chance) {
            int amount = plugin.getConfigManager().getConfig().getInt("drop-amount.max", 1);
            for (int i = 0; i < amount; i++) {
                e.getDrops().add(plugin.getGiftManager().createGift());
            }
        }
    }
}
