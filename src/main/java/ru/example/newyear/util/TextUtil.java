package ru.example.newyear.util;

import org.bukkit.ChatColor;
import org.bukkit.plugin.Plugin;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TextUtil {
    private static Plugin plugin;
    private static final Pattern HEX_COLOR = Pattern.compile("&#([A-Fa-f0-9]{6})");

    public static void init(Plugin p) { plugin = p; }

    /** Переводит обычные &-коды и HEX-цвета вида &#55E7FF в формат Minecraft. */
    public static String color(String s) {
        if (s == null) return "";
        Matcher matcher = HEX_COLOR.matcher(s);
        StringBuffer out = new StringBuffer();
        while (matcher.find()) {
            String replacement = legacyHex(matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(out);
        return ChatColor.translateAlternateColorCodes('&', out.toString());
    }

    /** Плавный градиент от светло-голубого к глубокому синему по каждой букве. */
    public static String gradient(String text) {
        return gradient(text, 0x55E7FF, 0x245BFF);
    }

    public static String gradient(String text, int startRgb, int endRgb) {
        if (text == null || text.isEmpty()) return "";
        int[] points = text.codePoints().toArray();
        int visible = 0;
        for (int point : points) if (point != ' ') visible++;
        if (visible == 0) return text;

        StringBuilder result = new StringBuilder();
        int index = 0;
        for (int point : points) {
            if (point == ' ') {
                result.append(' ');
                continue;
            }
            double ratio = visible <= 1 ? 0.0 : (double) index / (visible - 1);
            int red = channel(startRgb, endRgb, 16, ratio);
            int green = channel(startRgb, endRgb, 8, ratio);
            int blue = channel(startRgb, endRgb, 0, ratio);
            String hex = String.format("%02X%02X%02X", red, green, blue);
            result.append(legacyHex(hex));
            result.appendCodePoint(point);
            index++;
        }
        return result.toString();
    }

    private static String legacyHex(String hex) {
        StringBuilder out = new StringBuilder("§x");
        for (char c : hex.toCharArray()) out.append('§').append(c);
        return out.toString();
    }

    private static int channel(int start, int end, int shift, double ratio) {
        int a = (start >> shift) & 0xFF;
        int b = (end >> shift) & 0xFF;
        return (int) Math.round(a + (b - a) * ratio);
    }
}
