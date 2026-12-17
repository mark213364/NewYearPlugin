package ru.example.newyear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class SantaBagManager {
    private final NamespacedKey bagKey;
    private static final Material BAG_MATERIAL = Material.matchMaterial("red_bundle");

    public SantaBagManager(NewYearPlugin plugin) {
        this.bagKey = new NamespacedKey(plugin, "santa_bag");
    }

    public boolean isBag(ItemStack item) {
        if (item == null || BAG_MATERIAL == null) return false;
        if (item.getType() != BAG_MATERIAL) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(bagKey, PersistentDataType.BYTE);
    }

    public ItemStack createBag() {
        if (BAG_MATERIAL == null) {
            // fallback, если red_bundle не найден в API
            return new ItemStack(Material.PAPER);
        }
        ItemStack item = new ItemStack(BAG_MATERIAL);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(bagKey, PersistentDataType.BYTE, (byte) 1);
            meta.displayName(Component.text("§9§kabcde§r§r§9 Загадочный мешок §r§9§kabcde§r§r", NamedTextColor.RED));
            meta.lore(List.of(Component.text("Напоминает мешок санты", NamedTextColor.GRAY)));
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
