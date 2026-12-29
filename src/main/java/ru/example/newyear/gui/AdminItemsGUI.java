package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.GuiStyle;

import java.util.*;

public final class AdminItemsGUI {
    private static final String TITLE = "§0✦ Админские предметы";
    private static final int[] SLOTS = {
            10,11,12,13,14,15,16,19,20,21,22,23,24,25,
            28,29,30,31,32,33,34,37,38,39,40,41,42,43
    };
    private final NewYearPlugin plugin;
    private final Map<Inventory, Page> pages = new WeakHashMap<>();

    public AdminItemsGUI(NewYearPlugin plugin) { this.plugin = plugin; }
    public boolean isInventory(Inventory inventory) { return pages.containsKey(inventory); }

    public void open(Player player, int page) {
        List<ItemStack> items = collectItems();
        int maxPage = Math.max(0, (items.size() - 1) / SLOTS.length);
        page = Math.max(0, Math.min(page, maxPage));
        Inventory inv = Bukkit.createInventory(null, 54, TITLE);
        GuiStyle.fill(inv);
        pages.put(inv, new Page(page, items));
        for (int i = 0; i < SLOTS.length; i++) {
            int index = page * SLOTS.length + i;
            if (index >= items.size()) break;
            ItemStack display = items.get(index).clone();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<String> lore = meta.hasLore() && meta.getLore() != null
                        ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
                lore.add("§8");
                lore.add("§eНажмите, чтобы выдать себе предмет");
                meta.setLore(lore);
                display.setItemMeta(meta);
            }
            inv.setItem(SLOTS[i], display);
        }
        inv.setItem(45, button(Material.SPECTRAL_ARROW, "§eПредыдущая страница"));
        inv.setItem(49, button(Material.BARRIER, "§cЗакрыть"));
        inv.setItem(53, button(Material.SPECTRAL_ARROW, "§eСледующая страница"));
        inv.setItem(47, button(Material.PAPER, "§7Страница §f" + (page + 1) + "§7/§f" + (maxPage + 1),
                "§7Всего предметов: §f" + items.size()));
        player.openInventory(inv);
    }

    public void handleClick(Player player, Inventory inv, int slot) {
        Page page = pages.get(inv);
        if (page == null) return;
        if (slot == 49) { player.closeInventory(); return; }
        if (slot == 45) { open(player, page.index - 1); return; }
        if (slot == 53) { open(player, page.index + 1); return; }
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i] != slot) continue;
            int index = page.index * SLOTS.length + i;
            if (index >= page.items.size()) return;
            ItemStack reward = page.items.get(index).clone();
            ItemMeta meta = reward.getItemMeta();
            if (meta != null && meta.hasLore()) {
                List<String> lore = new ArrayList<>(meta.getLore());
                lore.removeIf(line -> line.equals("§8") || line.equals("§eНажмите, чтобы выдать себе предмет"));
                meta.setLore(lore);
                reward.setItemMeta(meta);
            }
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(reward);
            overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
            player.sendMessage("§aПредмет выдан: §f" + reward.getType());
            return;
        }
    }

    private List<ItemStack> collectItems() {
        List<ItemStack> items = new ArrayList<>();
        plugin.getArtifactManager().all().forEach(artifact -> items.add(plugin.getArtifactManager().createItem(artifact.id())));
        for (String id : plugin.getPotionManager().getEnabledIds()) {
            ItemStack potion = plugin.getPotionManager().createPotion(id);
            if (potion != null) items.add(potion);
        }
        // Особые инструменты с кастомными зачарованиями.
        items.add(plugin.getCustomEnchantmentManager().createMegaBulldozer());
        items.add(plugin.getCustomEnchantmentManager().createGodsTouch());

        // Новые расходники и особые виды TNT.
        items.add(plugin.getWinterConsumablesManager().createItem(ru.example.newyear.WinterConsumablesManager.ICE_TRAP));
        items.add(plugin.getWinterConsumablesManager().createItem(ru.example.newyear.WinterConsumablesManager.NORTH_WIND));
        items.add(plugin.getWinterConsumablesManager().createItem(ru.example.newyear.WinterConsumablesManager.SNOW_WALL));
        items.add(plugin.getTierTntManager().createItem("white", 1));
        items.add(plugin.getTierTntManager().createItem("black", 1));
        items.add(plugin.getNewYearPassManager().createPremiumAccessItem());

        // Подарки и предметы новогоднего хаба.
        items.add(plugin.getGiftManager().createGift());
        items.add(plugin.getGoldenGiftManager().createGift());
        items.add(plugin.getSantaBagManager().createBag());
        return items;
    }

    private ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private record Page(int index, List<ItemStack> items) {}
}
