package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

public class GoldenGiftManager {
    private final NamespacedKey key;

    public GoldenGiftManager(NewYearPlugin plugin) {
        key = new NamespacedKey(plugin, "grinch_golden_gift");
    }

    public ItemStack createGift() {
        ItemStack item = new ItemStack(Material.GOLD_BLOCK);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§6§l✦ ЗОЛОТОЙ ПОДАРОК ✦");
        meta.setLore(List.of("§7Подарок, который оставил Гринч.", "§eПКМ — открыть золотую рулетку"));
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    public boolean isGift(ItemStack item) {
        return item != null && item.getType() == Material.GOLD_BLOCK && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public boolean takeGift(Player player) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            ItemStack item = player.getInventory().getItem(slot);
            if (!isGift(item)) continue;
            if (item.getAmount() > 1) item.setAmount(item.getAmount() - 1);
            else player.getInventory().setItem(slot, null);
            return true;
        }
        return false;
    }
}