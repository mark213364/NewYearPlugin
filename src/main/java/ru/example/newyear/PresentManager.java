package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;

public class PresentManager {

    private final NewYearPlugin plugin;
    private static final String TEXTURE_URL = "http://textures.minecraft.net/texture/12919c67317c7678438ff520c98dde0e3b4d68769c8938a5a3de2968edfc7314";

    public PresentManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public ItemStack createPresent() {
        ItemStack head = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) head.getItemMeta();
        if (meta == null) return head;

        PlayerProfile profile = Bukkit.createPlayerProfile("Present");
        PlayerTextures textures = profile.getTextures();
        try {
            textures.setSkin(new URL(TEXTURE_URL));
        } catch (MalformedURLException e) {
            plugin.getLogger().warning("Не удалось загрузить текстуру подарка: " + e.getMessage());
        }
        profile.setTextures(textures);

        meta.setOwnerProfile(profile);
        meta.setDisplayName("§6§lПодарок");
        meta.setLore(List.of("§7Положите в мешок санты"));
        head.setItemMeta(meta);
        return head;
    }

    public ItemStack createSantaBag() {
        ItemStack bag = new ItemStack(Material.RED_BUNDLE);
        ItemMeta meta = bag.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c§lМешок Санты");
            meta.setLore(List.of("§7ПКМ — открыть меню сдачи"));
            bag.setItemMeta(meta);
        }
        return bag;
    }

    public boolean isPresent(ItemStack item) {
        if (item == null || item.getType() != Material.PLAYER_HEAD) return false;
        if (!item.hasItemMeta() || item.getItemMeta() == null) return false;
        String name = ChatColor.stripColor(item.getItemMeta().getDisplayName());
        return "Подарок".equals(name);
    }
}
