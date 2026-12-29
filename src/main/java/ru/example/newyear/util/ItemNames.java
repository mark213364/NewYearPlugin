package ru.example.newyear.util;

import org.bukkit.Material;

public final class ItemNames {
    private ItemNames() {}

    public static String russian(Material material) {
        return switch (material) {
            case GOLDEN_APPLE -> "Золотое яблоко";
            case ENCHANTED_GOLDEN_APPLE -> "Зачарованное золотое яблоко";
            case DIAMOND -> "Алмаз";
            case EMERALD -> "Изумруд";
            case NETHERITE_INGOT -> "Незеритовый слиток";
            case TOTEM_OF_UNDYING -> "Тотем бессмертия";
            case COAST_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Берег»";
            case SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Дозорный»";
            case DUNE_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Дюны»";
            case TIDE_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Прилив»";
            case WARD_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Обитель»";
            case SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Тишина»";
            case SPAWNER -> "Спавнер";
            case CREEPER_SPAWN_EGG -> "Яйцо призыва крипера";
            default -> material.name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ');
        };
    }
}
