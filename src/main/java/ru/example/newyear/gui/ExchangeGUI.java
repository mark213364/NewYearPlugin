package ru.example.newyear.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.TextUtil;

import java.util.ArrayList;
import java.util.List;

public class ExchangeGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;
    private final int centerSlot;
    private final NamespacedKey modeKey;

    public ExchangeGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.color(plugin.getConfigManager().getSettings().getString("exchange-gui.title", "&6Сдача подарков"));
        this.size = plugin.getConfigManager().getSettings().getInt("exchange-gui.size", 27);
        this.centerSlot = plugin.getConfigManager().getSettings().getInt("exchange-gui.center-slot", 13);
        this.modeKey = new NamespacedKey(plugin, "roulette_mode");
    }

    public void open(Player p) {
        Inventory inv = Bukkit.createInventory(null, size, title);

        String mode = getMode(p);
        String modeDisplay = plugin.getConfigManager().getSettings().getString(
                "roulette.modes." + mode + ".display", mode);

        ItemStack center = plugin.getGiftManager().createGift();
        ItemMeta meta = center.getItemMeta();
        if (meta != null) {
            LegacyComponentSerializer ser = LegacyComponentSerializer.legacySection();
            meta.lore(List.of(
                    ser.deserialize("§7Режим открытия: " + modeDisplay),
                    ser.deserialize("§eЛКМ §7— открыть рулетку"),
                    ser.deserialize("§eПКМ §7— переключить режим")
            ));
            center.setItemMeta(meta);
        }

        inv.setItem(centerSlot, center);
        p.openInventory(inv);
    }

    public void handleClick(Player p, int slot, boolean rightClick) {
        if (slot != centerSlot) return;

        if (rightClick) {
            // ПКМ — переключаем режим
            String current = getMode(p);
            String next = current.equals("single") ? "triple" : "single";
            setMode(p, next);
            p.sendMessage("§aРежим открытия переключён на: §6" + next);
            open(p); // перерисовываем GUI с новым лором
        } else {
            // ЛКМ — открываем рулетку
            String mode = getMode(p);
            int cost = plugin.getConfigManager().getSettings().getInt(
                    "roulette.modes." + mode + ".cost", 1);

            if (!plugin.getGiftManager().takeGifts(p, cost)) {
                p.sendMessage("§cНедостаточно подарков! Нужно: " + cost);
                return;
            }

            p.closeInventory();
            plugin.getRouletteGUI().open(p, mode.equals("triple") ? 3 : 1);
        }
    }

    private String getMode(Player p) {
        return p.getPersistentDataContainer().getOrDefault(
                modeKey, PersistentDataType.STRING, "single");
    }

    private void setMode(Player p, String mode) {
        p.getPersistentDataContainer().set(modeKey, PersistentDataType.STRING, mode);
    }

    public String getTitle() {
        return title;
    }
}
