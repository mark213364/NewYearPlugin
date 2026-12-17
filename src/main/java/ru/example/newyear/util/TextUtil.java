package ru.example.newyear.util;

import org.bukkit.ChatColor;
import org.bukkit.plugin.Plugin;

public class TextUtil {
    private static Plugin plugin;

    public static void init(Plugin p) { plugin = p; }

    public static String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
