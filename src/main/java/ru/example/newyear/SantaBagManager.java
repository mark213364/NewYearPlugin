package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class SantaBagManager {
    private final NamespacedKey bagKey;

    public SantaBagManager(NewYearPlugin plugin) {
        this.bagKey = new NamespacedKey(plugin, "santa_bag");
    }

    public boolean isBag(ItemStack item) {
        if (item == null) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(bagKey, PersistentDataType.BYTE);
    }

    public ItemStack createBag() {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(bagKey, PersistentDataType.BYTE, (byte) 1);
            item.setItemMeta(meta);
        }
        return item;
    }

    public void give(Player p) {
        if (countBags(p) > 0) return;
        p.getInventory().addItem(createBag());
    }

    public void ensureSingle(Player p) {
        int count = 0;
        for (ItemStack item : p.getInventory().getContents()) {
            if (isBag(item)) {
                count++;
                if (count > 1) item.setAmount(0);
            }
        }
    }

    public int countBags(Player p) {
        int count = 0;
        for (ItemStack item : p.getInventory().getContents()) {
            if (isBag(item)) count++;
        }
        return count;
    }
}
