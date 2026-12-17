package ru.example.newyear;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;

public class PlayerDataManager {
    private final NamespacedKey bagKey;

    public PlayerDataManager(NewYearPlugin plugin) {
        this.bagKey = new NamespacedKey(plugin, "received_santa_bag");
    }

    public boolean hasReceivedBag(Player p) {
        return p.getPersistentDataContainer().has(bagKey, PersistentDataType.BYTE);
    }

    public void markReceivedBag(Player p) {
        p.getPersistentDataContainer().set(bagKey, PersistentDataType.BYTE, (byte) 1);
    }
}
