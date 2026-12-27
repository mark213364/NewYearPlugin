package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.example.newyear.CustomEnchantmentManager;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.TextUtil;

import java.util.*;

public class EnchantmentGUI {
    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Inventory, List<String>> ids = new WeakHashMap<>();

    public EnchantmentGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, TextUtil.gradient("✦ Книга зачарований ✦", 0x55E7FF, 0xA56BFF));
        int[] slots = {10,11,12,13,14,15,16,19,20,21,22,23,24,25};
        List<String> page = new ArrayList<>();
        int index = 0;
        for (CustomEnchantmentManager.Enchant enchant : plugin.getCustomEnchantmentManager().all()) {
            if (index >= slots.length) break;
            ItemStack icon = new ItemStack(icon(enchant.id()));
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(TextUtil.gradient("✦ " + enchant.name(), 0x55E7FF, 0xA56BFF));
                meta.setLore(List.of("§7" + enchant.description(), "§7Уровни: §f" + enchant.levels(),
                        "§7Шанс со стола: §f" + Math.round(plugin.getEnchantmentsConfig().getDouble("enchants." + enchant.id() + ".chance", 0.10) * 100) + "%", "§8", "§eПолучается случайно при зачаровании на столе."));
                icon.setItemMeta(meta);
            }
            inv.setItem(slots[index++], icon);
            page.add(enchant.id());
        }
        ItemStack info = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        if (infoMeta != null) {
            infoMeta.setDisplayName("§eКак пользоваться");
            infoMeta.setLore(List.of("§7Книга показывает новые зачарования.", "§7Шанс указан у каждого отдельно.", "§7Они случайно выпадают со стола."));
            info.setItemMeta(infoMeta);
        }
        inv.setItem(4, info);
        ItemStack close = new ItemStack(Material.BARRIER);
        ItemMeta closeMeta = close.getItemMeta();
        if (closeMeta != null) { closeMeta.setDisplayName("§cЗакрыть"); close.setItemMeta(closeMeta); }
        inv.setItem(49, close);
        inventories.add(inv);
        ids.put(inv, page);
        player.openInventory(inv);
    }

    private Material icon(String id) {
        return switch (id) {
            case "bulldozer" -> Material.DIAMOND_PICKAXE;
            case "magnet" -> Material.COMPASS;
            case "autosmelt" -> Material.FURNACE;
            case "lumberjack" -> Material.DIAMOND_AXE;
            case "pinger" -> Material.AMETHYST_SHARD;
            default -> Material.ENCHANTED_BOOK;
        };
    }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    public void handleClick(Player player, Inventory inv, int slot) {
        if (slot == 49) { player.closeInventory(); return; }
        int[] slots = {10,11,12,13,14,15,16,19,20,21,22,23,24,25};
        int index = -1;
        for (int i = 0; i < slots.length; i++) if (slots[i] == slot) index = i;
        List<String> page = ids.get(inv);
        if (index < 0 || page == null || index >= page.size()) return;
        String id = page.get(index);
        double chance = plugin.getEnchantmentsConfig().getDouble("enchants." + id + ".chance", 0.10);
        player.sendMessage("§d✦ §f" + id + " §7может выпасть со стола с шансом §f" + Math.round(Math.max(0.0, Math.min(0.20, chance)) * 100) + "%§7. Зачаруйте подходящий предмет на столе.");
    }
}
