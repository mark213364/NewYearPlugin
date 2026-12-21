package ru.example.newyear;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

public class PlayerDataManager {
    private final NamespacedKey bagKey;
    private final NamespacedKey hitsKey;

    public PlayerDataManager(NewYearPlugin plugin) {
        this.bagKey = new NamespacedKey(plugin, "received_santa_bag");
        this.hitsKey = new NamespacedKey(plugin, "snowfight_total_hits");
    }

    public boolean hasReceivedBag(Player p) {
        return p.getPersistentDataContainer().has(bagKey, PersistentDataType.BYTE);
    }

    public void markReceivedBag(Player p) {
        p.getPersistentDataContainer().set(bagKey, PersistentDataType.BYTE, (byte) 1);
    }

    public int getHits(Player player) {
        return Math.max(0, player.getPersistentDataContainer()
                .getOrDefault(hitsKey, PersistentDataType.INTEGER, 0));
    }

    public int addHit(Player player) {
        int hits = getHits(player);
        if (hits < Integer.MAX_VALUE) hits++;
        player.getPersistentDataContainer().set(hitsKey, PersistentDataType.INTEGER, hits);
        return hits;
    }
}
