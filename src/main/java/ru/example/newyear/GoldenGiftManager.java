package ru.example.newyear;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

public class GoldenGiftManager implements Listener {
    private static final String GIFT_TEXTURE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYmNhYWQ4NmM3MDhlYjI3NzczYTY0ZjkzNDc5ZTM5ZjA0NDJhNWNlMDg2YjYzMjk2YzdiN2QxY2Y1MTE2MDk1NiJ9fX0=";

    private final NamespacedKey key;

    public GoldenGiftManager(NewYearPlugin plugin) {
        key = new NamespacedKey(plugin, "grinch_golden_gift");
    }

    public ItemStack createGift() {
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        ItemMeta itemMeta = item.getItemMeta();
        if (!(itemMeta instanceof SkullMeta meta)) return item;

        PlayerProfile profile = Bukkit.createProfile(
                UUID.nameUUIDFromBytes("newyear:grinch_golden_gift".getBytes(StandardCharsets.UTF_8)));
        profile.setProperty(new ProfileProperty("textures", GIFT_TEXTURE));
        meta.setPlayerProfile(profile);

        meta.setDisplayName(ru.example.newyear.util.ItemStyle.boldGradient("[★] Золотой подарок", 3));
        meta.setLore(List.of(
                "§8━━━━━━━━━━━━━━━━━━━━",
                "§7Редкий подарок, оставленный Гринчем.",
                "§eПКМ — открыть золотую рулетку",
                "§8━━━━━━━━━━━━━━━━━━━━"
        ));
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler(ignoreCancelled = true)
    public void onGiftPlace(BlockPlaceEvent event) {
        if (isGift(event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cЗолотой подарок нельзя ставить на землю. Используй ПКМ, чтобы открыть его.");
        }
    }

    public boolean isGift(ItemStack item) {
        return item != null && item.getType() == Material.PLAYER_HEAD && item.hasItemMeta()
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
