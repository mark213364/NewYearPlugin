package ru.example.newyear.gui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.GuiStyle;
import ru.example.newyear.util.TextUtil;

import java.util.List;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

public class ExchangeGUI {
    private final NewYearPlugin plugin;
    private final String title;
    private final int size;
    private final int centerSlot;
    private final NamespacedKey modeKey;
    private final Set<Inventory> openInventories = Collections.newSetFromMap(new WeakHashMap<>());

    public ExchangeGUI(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.title = TextUtil.gradient(plugin.getConfigManager().getSettings().getString("exchange-gui.title", "✦ Обмен подарков ✦"));
        int configuredSize = plugin.getConfigManager().getSettings().getInt("exchange-gui.size", 27);
        this.size = configuredSize >= 9 && configuredSize <= 54 && configuredSize % 9 == 0 ? configuredSize : 27;
        int configuredCenter = plugin.getConfigManager().getSettings().getInt("exchange-gui.center-slot", 13);
        this.centerSlot = configuredCenter >= 0 && configuredCenter < this.size ? configuredCenter : this.size / 2;
        this.modeKey = new NamespacedKey(plugin, "roulette_mode");
    }

    public void open(Player p) {
        Inventory inv = Bukkit.createInventory(null, size, title);
        GuiStyle.fill(inv);
        openInventories.add(inv);

        String mode = getMode(p);
        if (mode == null) {
            p.sendMessage("§cСейчас отключены оба режима открытия рулетки.");
            return;
        }
        String modeDisplayRaw = plugin.getConfigManager().getSettings().getString(
                "roulette.modes." + mode + ".display", mode);

        LegacyComponentSerializer ser = LegacyComponentSerializer.legacySection();
        Component modeDisplay = ser.deserialize(TextUtil.color(modeDisplayRaw))
                .decoration(TextDecoration.ITALIC, false);

        ItemStack center = plugin.getGiftManager().createGift();
        ItemMeta meta = center.getItemMeta();
        if (meta != null) {
            meta.lore(List.of(
                    Component.text("Режим открытия: ", NamedTextColor.GRAY)
                            .decoration(TextDecoration.ITALIC, false)
                            .append(modeDisplay),
                    Component.text("ЛКМ — открыть рулетку", NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false),
                    Component.text("ПКМ — сменить режим", NamedTextColor.YELLOW)
                            .decoration(TextDecoration.ITALIC, false)
            ));
            center.setItemMeta(meta);
        }

        inv.setItem(centerSlot, center);

        ItemStack collection = new ItemStack(org.bukkit.Material.ENCHANTED_BOOK);
        ItemMeta collectionMeta = collection.getItemMeta();
        if (collectionMeta != null) {
            collectionMeta.displayName(Component.text("✦ Коллекция артефактов ✦", NamedTextColor.LIGHT_PURPLE)
                    .decoration(TextDecoration.ITALIC, false));
            collectionMeta.lore(List.of(
                    Component.text("Сферы и талисманы", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("Посмотреть способности и характеристики", NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false),
                    Component.text("ЛКМ — открыть коллекцию", NamedTextColor.GREEN).decoration(TextDecoration.ITALIC, false)
            ));
            collection.setItemMeta(collectionMeta);
        }
        inv.setItem(15, collection);
        p.openInventory(inv);
    }

    public void handleClick(Player p, int slot, boolean rightClick) {
        if (slot == 15) {
            plugin.getArtifactGUI().openCategories(p);
            return;
        }
        if (slot != centerSlot) return;

        if (rightClick) {
            String current = getMode(p);
            if (current == null) {
                p.sendMessage("§cСейчас отключены оба режима открытия рулетки.");
                return;
            }
            String next = current.equals("single") ? "triple" : "single";
            if (!isModeEnabled(next)) {
                p.sendMessage("§cЭтот режим сейчас отключён.");
                return;
            }
            setMode(p, next);
            String nextDisplay = plugin.getConfigManager().getSettings().getString(
                    "roulette.modes." + next + ".display", next);
            p.sendMessage("§aРежим открытия изменён: §6" + TextUtil.color(nextDisplay));
            open(p);
        } else {
            String mode = getMode(p);
            if (mode == null) {
                p.sendMessage("§cСейчас отключены оба режима открытия рулетки.");
                return;
            }
            if (!isModeEnabled(mode)) {
                p.sendMessage("§cЭтот режим сейчас отключён.");
                return;
            }
            int cost = Math.max(1, plugin.getConfigManager().getSettings().getInt(
                    "roulette.modes." + mode + ".cost", 1));

            if (!plugin.getGiftManager().takeGifts(p, cost)) {
                p.sendMessage("§cНедостаточно подарков! Нужно: " + cost);
                return;
            }

            p.closeInventory();
            plugin.getRouletteGUI().open(p, mode.equals("triple") ? 3 : 1, cost);
        }
    }

    private String getMode(Player p) {
        String mode = p.getPersistentDataContainer().getOrDefault(
                modeKey, PersistentDataType.STRING, "single");
        if ((mode.equals("single") || mode.equals("triple")) && isModeEnabled(mode)) return mode;
        if (isModeEnabled("single")) return "single";
        if (isModeEnabled("triple")) return "triple";
        return null;
    }

    private boolean isModeEnabled(String mode) {
        return plugin.getConfigManager().getSettings()
                .getBoolean("roulette.modes." + mode + ".enabled", true);
    }

    public boolean isExchangeInventory(Inventory inventory) {
        return openInventories.contains(inventory);
    }

    private void setMode(Player p, String mode) {
        p.getPersistentDataContainer().set(modeKey, PersistentDataType.STRING, mode);
    }

    public String getTitle() {
        return title;
    }
}
