package ru.example.newyear;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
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
        plugin.getLogger().info("SantaBagManager: BAG_MATERIAL = " + BAG_MATERIAL);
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
            return new ItemStack(Material.PAPER);
        }

        ItemStack item = new ItemStack(BAG_MATERIAL);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(bagKey, PersistentDataType.BYTE, (byte) 1);

            LegacyComponentSerializer ser = LegacyComponentSerializer.legacySection();
            Component name = ser.deserialize("§f§kabcde§r§r §cЗагадочный мешок §r§f§kabcde§r§r")
                    .decoration(TextDecoration.ITALIC, false);
            Component lore = ser.deserialize("§7Напоминает мешок санты")
                    .decoration(TextDecoration.ITALIC, false);

            meta.displayName(name);
            meta.lore(List.of(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    public void give(Player p) {
        if (countBags(p) > 0) return;
        p.getInventory().addItem(createBag());
    }

    public void ensureSingle(Player p) {
        boolean found = false;
        for (int i = 0; i < p.getInventory().getSize(); i++) {
            ItemStack item = p.getInventory().getItem(i);
            if (!isBag(item)) continue;
            if (found) {
                p.getInventory().setItem(i, null);
            } else {
                found = true;
                if (item.getAmount() > 1) item.setAmount(1);
            }
        }
    }

    public int countBags(Player p) {
        int count = 0;
        for (ItemStack item : p.getInventory().getContents()) {
            if (isBag(item)) count += item.getAmount();
        }
        return count;
    }
}
