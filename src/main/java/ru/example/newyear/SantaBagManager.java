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
import ru.example.newyear.util.TextUtil;

public class SantaBagManager {
    private final NamespacedKey bagKey;
    private final Material bagMaterial;

    public SantaBagManager(NewYearPlugin plugin) {
        this.bagKey = new NamespacedKey(plugin, "santa_bag");
        Material material = Material.matchMaterial("red_bundle");
        if (material == null) material = Material.matchMaterial("bundle");
        if (material == null) material = Material.PAPER;
        this.bagMaterial = material;
        plugin.getLogger().info("SantaBagManager: bag material = " + bagMaterial);
    }

    public boolean isBag(ItemStack item) {
        if (item == null || item.getType() != bagMaterial) return false;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        return meta.getPersistentDataContainer().has(bagKey, PersistentDataType.BYTE);
    }

    public ItemStack createBag() {
        ItemStack item = new ItemStack(bagMaterial);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.getPersistentDataContainer().set(bagKey, PersistentDataType.BYTE, (byte) 1);

            LegacyComponentSerializer ser = LegacyComponentSerializer.legacySection();
            Component name = ser.deserialize(ru.example.newyear.util.ItemStyle.boldGradient("[★] Мешок Санты", 4))
                    .decoration(TextDecoration.ITALIC, false);
            Component lore = ser.deserialize("§7ПКМ — открыть новогодний хаб")
                    .decoration(TextDecoration.ITALIC, false);

            meta.displayName(name);
            meta.lore(List.of(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    public boolean give(Player p) {
        if (countBags(p) > 0) return true;
        if (!p.getInventory().addItem(createBag()).isEmpty()) {
            p.sendMessage("§eОсвободите место в инвентаре, чтобы получить мешок Санты.");
            return false;
        }
        return true;
    }

    public void ensureSingle(Player p) {
        // Удаляем мешки, оставшиеся в эндер-сундуке от старых версий плагина.
        ItemStack[] enderContents = p.getEnderChest().getContents();
        boolean enderChanged = false;
        for (int i = 0; i < enderContents.length; i++) {
            if (isBag(enderContents[i])) {
                enderContents[i] = null;
                enderChanged = true;
            }
        }
        if (enderChanged) p.getEnderChest().setContents(enderContents);

        // Предмет на курсоре тоже считается принадлежащим игроку мешком.
        // Если мешок уже на курсоре, убираем возможные дубликаты из инвентаря,
        // но не выдаём новый и не трогаем предмет в руке курсора.
        boolean found = isBag(p.getItemOnCursor());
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
        // Bukkit хранит курсор отдельно от PlayerInventory#getContents().
        ItemStack cursor = p.getItemOnCursor();
        if (isBag(cursor)) count += cursor.getAmount();
        return count;
    }
}
