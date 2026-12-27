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
    private static final int[] SLOTS = {10,11,12,13,14,15,16,19,20,21,22,23,24,25};
    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Inventory, List<String>> ids = new WeakHashMap<>();
    private final Map<Inventory, Integer> pages = new WeakHashMap<>();

    public EnchantmentGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public void open(Player player) { openPage(player, 0); }

    private void openPage(Player player, int pageNumber) {
        List<CustomEnchantmentManager.Enchant> all = new ArrayList<>(plugin.getCustomEnchantmentManager().all());
        int pageCount = Math.max(1, (all.size() + SLOTS.length - 1) / SLOTS.length);
        int pageIndex = Math.max(0, Math.min(pageCount - 1, pageNumber));
        Inventory inv = Bukkit.createInventory(null, 54, TextUtil.gradient("✦ Книга зачарований ✦", 0x55E7FF, 0xA56BFF));
        List<String> pageIds = new ArrayList<>();
        int start = pageIndex * SLOTS.length;
        for (int i = 0; i < SLOTS.length && start + i < all.size(); i++) {
            CustomEnchantmentManager.Enchant enchant = all.get(start + i);
            ItemStack icon = new ItemStack(icon(enchant.id()));
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                double chance = Math.max(0.0, Math.min(0.20,
                        plugin.getEnchantmentsConfig().getDouble("enchants." + enchant.id() + ".chance", 0.10)));
                meta.setDisplayName(TextUtil.gradient("✦ " + enchant.name(), 0x55E7FF, 0xA56BFF));
                meta.setLore(List.of("§7" + enchant.description(), "§7Уровни: §f" + enchant.levels(),
                        "§7Шанс со стола: §f" + Math.round(chance * 100) + "%",
                        "§8", "§eСлучайно выпадает при зачаровании на столе."));
                icon.setItemMeta(meta);
            }
            inv.setItem(SLOTS[i], icon);
            pageIds.add(enchant.id());
        }
        ItemStack info = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        if (infoMeta != null) {
            infoMeta.setDisplayName("§eКак пользоваться");
            infoMeta.setLore(List.of("§7Книга показывает доступные особые чары.",
                    "§7Шанс указан у каждого отдельно.", "§7Страниц: §f" + (pageIndex + 1) + "/" + pageCount));
            info.setItemMeta(infoMeta);
        }
        inv.setItem(4, info);
        if (pageIndex > 0) inv.setItem(48, named(Material.ARROW, "§e← Предыдущая страница"));
        inv.setItem(49, named(Material.BARRIER, "§cЗакрыть"));
        if (pageIndex + 1 < pageCount) inv.setItem(50, named(Material.ARROW, "§eСледующая страница →"));
        inventories.add(inv);
        ids.put(inv, pageIds);
        pages.put(inv, pageIndex);
        player.openInventory(inv);
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) { meta.setDisplayName(name); item.setItemMeta(meta); }
        return item;
    }

    private Material icon(String id) {
        return switch (id) {
            case "bulldozer" -> Material.DIAMOND_PICKAXE;
            case "magnet" -> Material.COMPASS;
            case "autosmelt" -> Material.FURNACE;
            case "lumberjack" -> Material.DIAMOND_AXE;
            case "pinger" -> Material.AMETHYST_SHARD;
            case "vampirism" -> Material.REDSTONE;
            case "poison" -> Material.SPIDER_EYE;
            case "detection" -> Material.ENDER_EYE;
            case "oxidation" -> Material.COPPER_INGOT;
            case "experienced" -> Material.EXPERIENCE_BOTTLE;
            case "stupor", "power", "corkscrew" -> Material.MACE;
            case "attraction" -> Material.LEAD;
            case "scout", "return" -> Material.TRIDENT;
            case "sniper" -> Material.BOW;
            case "demolition" -> Material.TNT;
            case "jumper" -> Material.RABBIT_FOOT;
            case "lavawalker" -> Material.MAGMA_CREAM;
            case "web" -> Material.COBWEB;
            case "unstable" -> Material.FIRE_CHARGE;
            case "heavy" -> Material.ANVIL;
            default -> Material.ENCHANTED_BOOK;
        };
    }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    public void handleClick(Player player, Inventory inv, int slot) {
        int page = pages.getOrDefault(inv, 0);
        if (slot == 49) { player.closeInventory(); return; }
        if (slot == 48 && page > 0) { openPage(player, page - 1); return; }
        List<CustomEnchantmentManager.Enchant> all = new ArrayList<>(plugin.getCustomEnchantmentManager().all());
        int pageCount = Math.max(1, (all.size() + SLOTS.length - 1) / SLOTS.length);
        if (slot == 50 && page + 1 < pageCount) { openPage(player, page + 1); return; }
        int index = -1;
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) index = i;
        List<String> pageIds = ids.get(inv);
        if (index < 0 || pageIds == null || index >= pageIds.size()) return;
        String id = pageIds.get(index);
        double chance = Math.max(0.0, Math.min(0.20,
                plugin.getEnchantmentsConfig().getDouble("enchants." + id + ".chance", 0.10)));
        player.sendMessage("§d✦ §f" + id + " §7может выпасть со стола с шансом §f"
                + Math.round(chance * 100) + "%§7. Зачаруйте подходящий предмет на столе.");
    }
}
