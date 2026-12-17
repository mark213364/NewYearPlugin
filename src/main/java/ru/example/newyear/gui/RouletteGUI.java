package ru.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import ru.newyear.NewYearPlugin;
import ru.newyear.util.ItemBuilder;
import ru.newyear.util.TextUtil;

public class RouletteGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;

    public RouletteGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings().getString("roulette.title", "&6Рулетка подарков"));
        this.size = plugin.getConfigManager().getSettings().getInt("roulette.size", 27);
    }

    public void open(Player p) {
        Inventory inv = Bukkit.createInventory(null, size, title);
        fillBorder(inv);
        p.openInventory(inv);
    }

    private void fillBorder(Inventory inv) {
        ItemStack glass = new ItemBuilder(Material.GRAY_STAINED_GLASS_PANE).name(" ").build();
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, glass);
        }
    }

    public String getTitle() { return title; }
}
