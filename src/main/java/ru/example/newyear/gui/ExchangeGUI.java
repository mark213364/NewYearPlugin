package ru.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.newyear.NewYearPlugin;
import ru.newyear.util.ItemBuilder;
import ru.newyear.util.TextUtil;

public class ExchangeGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;
    private final int buttonSlot;

    public ExchangeGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings().getString("exchange-gui.title", "&6Сдача подарков"));
        this.size = plugin.getConfigManager().getSettings().getInt("exchange-gui.size", 27);
        this.buttonSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.button-slot", 13);
    }

    public void open(Player p) {
        Inventory inv = Bukkit.createInventory(null, size, title);
        ItemStack btn = new ItemBuilder(org.bukkit.Material.PLAYER_HEAD)
                .name(plugin.getConfigManager().getSettings().getString("exchange-gui.button-name", "&eСдать подарок"))
                .lore("&7Нажмите, чтобы сдать 1 подарок", "&7и открыть рулетку")
                .build();
        inv.setItem(buttonSlot, btn);
        p.openInventory(inv);
    }

    public void handleClick(Player p) {
        p.sendMessage("§aПодарок сдан! Открываем рулетку...");
        plugin.getRouletteGUI().open(p);
    }

    public String getTitle() { return title; }
    public int getButtonSlot() { return buttonSlot; }
}
