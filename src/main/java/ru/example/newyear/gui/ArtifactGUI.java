package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.example.newyear.ArtifactManager;
import ru.example.newyear.util.GuiStyle;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.TextUtil;

import java.util.*;

public class ArtifactGUI {
    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Inventory, View> views = new WeakHashMap<>();

    private record View(ArtifactManager.Kind kind, String selected) {}

    public ArtifactGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public void openCategories(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, TextUtil.gradient("✦ Коллекция артефактов"));
        GuiStyle.fill(inv);
        inv.setItem(11, button(Material.PLAYER_HEAD, "§b✧ Сферы", "§7Магические сферы для слота головы", "§eНажмите, чтобы посмотреть"));
        inv.setItem(15, button(Material.TOTEM_OF_UNDYING, "§6✧ Талисманы", "§7Обереги для второй руки", "§eНажмите, чтобы посмотреть"));
        inv.setItem(22, button(Material.BARRIER, "§cНазад", "§7Вернуться в новогодний хаб"));
        inv.setItem(4, button(Material.BOOK, "§eТолько просмотр", "§7Предметы из этой коллекции нельзя забрать."));
        register(inv, new View(null, null));
        player.openInventory(inv);
    }

    public void openList(Player player, ArtifactManager.Kind kind) {
        Inventory inv = Bukkit.createInventory(null, 54,
                kind == ArtifactManager.Kind.SPHERE ? TextUtil.gradient("✧ Коллекция сфер") : TextUtil.gradient("✧ Коллекция талисманов"));
        GuiStyle.fill(inv);
        int slot = 10;
        for (ArtifactManager.Artifact artifact : plugin.getArtifactManager().all()) {
            if (plugin.getArtifactManager().kind(artifact) != kind) continue;
            inv.setItem(slot, plugin.getArtifactManager().createItem(artifact.id()));
            slot++;
            if (slot % 9 == 8) slot += 2;
        }
        inv.setItem(49, button(Material.ARROW, "§eНазад", "§7К категориям"));
        register(inv, new View(kind, null));
        player.openInventory(inv);
    }

    public void openDetails(Player player, ArtifactManager.Artifact artifact, ArtifactManager.Kind kind) {
        Inventory inv = Bukkit.createInventory(null, 27, TextUtil.gradient("✦ " + artifact.name()));
        GuiStyle.fill(inv);
        inv.setItem(13, plugin.getArtifactManager().createItem(artifact.id()));
        boolean equipped = artifact.id().equals(plugin.getArtifactManager().getId(player.getInventory().getHelmet()))
                || artifact.id().equals(plugin.getArtifactManager().getId(player.getInventory().getItemInOffHand()));
        inv.setItem(4, button(equipped ? Material.LIME_DYE : Material.GRAY_DYE,
                equipped ? "§a✦ Сейчас активен" : "§7Не экипирован",
                equipped ? "§7Бонусы этого артефакта действуют." : "§7Наденьте сферу на голову или талисман во вторую руку.",
                "§8Бонусы включаются автоматически."));
        inv.setItem(22, button(Material.ARROW, "§eНазад", "§7К коллекции"));
        register(inv, new View(kind, artifact.id()));
        player.openInventory(inv);
    }

    private ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(Arrays.asList(lore));
            item.setItemMeta(meta);
        }
        return item;
    }

    private void register(Inventory inv, View view) {
        inventories.add(inv);
        views.put(inv, view);
    }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    public void handleClick(Player player, Inventory inv, int rawSlot) {
        View view = views.get(inv);
        if (view == null) return;
        if (view.selected() != null) {
            if (rawSlot == 22) openList(player, view.kind());
            return;
        }
        if (view.kind() == null) {
            if (rawSlot == 11) openList(player, ArtifactManager.Kind.SPHERE);
            else if (rawSlot == 15) openList(player, ArtifactManager.Kind.TALISMAN);
            else if (rawSlot == 22) plugin.getHubGUI().openMain(player);
            return;
        }
        if (rawSlot == 49) {
            openCategories(player);
            return;
        }
        ItemStack clicked = inv.getItem(rawSlot);
        String id = plugin.getArtifactManager().getId(clicked);
        ArtifactManager.Artifact artifact = plugin.getArtifactManager().get(id);
        if (artifact != null && plugin.getArtifactManager().kind(artifact) == view.kind()) {
            openDetails(player, artifact, view.kind());
        }
    }
}
