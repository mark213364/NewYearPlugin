package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.ItemBuilder;
import ru.example.newyear.util.TextUtil;

public class ExchangeGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;

    public ExchangeGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings().getString("exchange-gui.title", "&6Сдача подарков"));
        this.size = plugin.getConfigManager().getSettings().getInt("exchange-gui.size", 27);
    }

    public void open(Player p) {
        Inventory inv = Bukkit.createInventory(null, size, title);

        // Центральный подарок
        int centerSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.center-slot", 13);
        String mode = p.getPersistentDataContainer().getOrDefault(
                new org.bukkit.NamespacedKey(plugin, "roulette_mode"), org.bukkit.persistence.PersistentDataType.STRING, "single");
        String modeDisplay = plugin.getConfigManager().getSettings().getString(
                "roulette.modes." + mode + ".display", mode);

        ItemStack gift = plugin.getGiftManager().createGift();
        ItemBuilder builder = new ItemBuilder(gift.getType());
        // В ItemBuilder нет метода setItemMeta, поэтому просто клонируем и меняем имя/лор
        ItemStack center = gift.clone();
        org.bukkit.inventory.meta.ItemMeta meta = center.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(TextUtil.color("&eПодарок"));
            meta.setLore(java.util.List.of(
                    TextUtil.color("&7Нажмите, чтобы открыть рулетку"),
                    TextUtil.color("&7Режим: " + modeDisplay)
            ));
            center.setItemMeta(meta);
        }
        inv.setItem(centerSlot, center);

        // Кнопки выбора режима
        int singleSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.single-slot", 11);
        int tripleSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.triple-slot", 15);

        inv.setItem(singleSlot, new ItemBuilder(Material.DIAMOND)
                .name("&a1 за раз")
                .lore("&7Стоимость: 1 подарок")
                .build());
        inv.setItem(tripleSlot, new ItemBuilder(Material.GOLD_INGOT)
                .name("&6 3 за раз")
                .lore("&7Стоимость: 3 подарка")
                .build());

        p.openInventory(inv);
    }

    public void handleClick(Player p, int slot) {
        int centerSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.center-slot", 13);
        int singleSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.single-slot", 11);
        int tripleSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.triple-slot", 15);

        if (slot == singleSlot) {
            setMode(p, "single");
            open(p);
        } else if (slot == tripleSlot) {
            setMode(p, "triple");
            open(p);
        } else if (slot == centerSlot) {
            String mode = getMode(p);
            int cost = plugin.getConfigManager().getSettings().getInt("roulette.modes." + mode + ".cost", 1);
            if (!plugin.getGiftManager().takeGifts(p, cost)) {
                p.sendMessage("§cНедостаточно подарков! Нужно: " + cost);
                return;
            }
            p.closeInventory();
            plugin.getRouletteGUI().open(p, mode.equals("triple") ? 3 : 1);
        }
    }

    private void setMode(Player p, String mode) {
        p.getPersistentDataContainer().set(new org.bukkit.NamespacedKey(plugin, "roulette_mode"),
                org.bukkit.persistence.PersistentDataType.STRING, mode);
    }

    private String getMode(Player p) {
        return p.getPersistentDataContainer().getOrDefault(
                new org.bukkit.NamespacedKey(plugin, "roulette_mode"),
                org.bukkit.persistence.PersistentDataType.STRING, "single");
    }

    public String getTitle() { return title; }
}
