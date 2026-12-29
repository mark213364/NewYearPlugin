package ru.example.newyear;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.UUID;

public class GiftManager {
    private final NamespacedKey giftKey;
    private static final String TEXTURE =
            "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTI5MTljNjczMTdjNzY3ODQzOGZmNTIwYzk4ZGRlMGUzYjRkNjg3NjljODkzOGE1YTNkZTI5NjhlZGZjNzMxNCJ9fX0=";

    public GiftManager(NewYearPlugin plugin) {
        this.giftKey = new NamespacedKey(plugin, "gift_item");
    }

    public boolean isGift(ItemStack item) {
        if (item == null || item.getType() != Material.PLAYER_HEAD) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(giftKey, PersistentDataType.BYTE);
    }

    public ItemStack createGift() {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        if (meta != null) {
            PlayerProfile profile = Bukkit.createProfile(UUID.fromString("00000000-0000-0000-0000-000000000001"));
            profile.setProperty(new ProfileProperty("textures", TEXTURE));
            meta.setPlayerProfile(profile);

            meta.getPersistentDataContainer().set(giftKey, PersistentDataType.BYTE, (byte) 1);
            meta.setMaxStackSize(16);

            // Название с §c§k§labcde и т.д.
            meta.setDisplayName(ru.example.newyear.util.ItemStyle.boldGradient("[★] Подарок", 9));
            meta.setLore(List.of("§5§oПодарок с сюрпризом§r§r"));

            item.setItemMeta(meta);
        }
        return item;
    }

    public int countGifts(Player p) {
        int count = 0;
        for (ItemStack item : p.getInventory().getContents()) {
            if (isGift(item)) count += item.getAmount();
        }
        return count;
    }

    public boolean takeGifts(Player p, int amount) {
        if (amount <= 0 || countGifts(p) < amount) return false;

        int left = amount;
        ItemStack[] contents = p.getInventory().getContents();

        for (int i = 0; i < contents.length && left > 0; i++) {
            ItemStack item = contents[i];
            if (isGift(item)) {
                int take = Math.min(item.getAmount(), left);
                item.setAmount(item.getAmount() - take);
                left -= take;
                if (item.getAmount() <= 0) {
                    p.getInventory().setItem(i, null);
                }
            }
        }
        return true;
    }
}
