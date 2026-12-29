package ru.example.newyear.util;

import java.util.regex.Pattern;

public final class ItemStyle {
    private static final int[][] PALETTES = {
        {0x55E7FF, 0x245BFF}, {0xFF79C6, 0x9B5DE5}, {0x7CF29A, 0x00A6A6},
        {0xFFE066, 0xFF7B00}, {0xFF8A65, 0xD7263D}, {0xB8F2E6, 0x5E60CE},
        {0xF9C6FF, 0x7B2CBF}, {0xA8E6FF, 0x3A86FF}, {0xFDE68A, 0x16A34A},
        {0xFFB4A2, 0x6D597A}, {0xC7F9CC, 0x38A3A5}, {0xE0AAFF, 0xFF5D8F}
    };
    private static final Pattern LEGACY = Pattern.compile("(?i)§[0-9A-FK-ORX]");
    private ItemStyle() {}

    public static int paletteCount() { return PALETTES.length; }
    public static int paletteStart(int index) { return PALETTES[Math.floorMod(index, PALETTES.length)][0]; }
    public static int paletteEnd(int index) { return PALETTES[Math.floorMod(index, PALETTES.length)][1]; }

    public static String boldGradient(String text, int paletteIndex) {
        String plain = LEGACY.matcher(text == null ? "" : text).replaceAll("");
        return "§l" + gradient(plain, paletteStart(paletteIndex), paletteEnd(paletteIndex));
    }

    private static String gradient(String text, int start, int end) {
        if (text.isEmpty()) return text;
        int[] points = text.codePoints().toArray();
        int visible = 0;
        for (int point : points) if (point != ' ') visible++;
        StringBuilder out = new StringBuilder();
        int index = 0;
        for (int point : points) {
            if (point == ' ') { out.append(' '); continue; }
            double ratio = visible <= 1 ? 0 : (double) index / (visible - 1);
            int rgb = (channel(start, end, 16, ratio) << 16)
                    | (channel(start, end, 8, ratio) << 8) | channel(start, end, 0, ratio);
            out.append("§x");
            for (char c : String.format("%06X", rgb).toCharArray()) out.append('§').append(c);
            out.appendCodePoint(point);
            index++;
        }
        return out.toString();
    }

    private static int channel(int a, int b, int shift, double ratio) {
        int x = (a >> shift) & 255, y = (b >> shift) & 255;
        return (int) Math.round(x + (y - x) * ratio);
    }
}
