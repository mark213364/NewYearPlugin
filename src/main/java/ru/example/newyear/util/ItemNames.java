package ru.example.newyear.util;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class ItemNames {
    private ItemNames() {}

    public static String dropName(ItemStack item) {
        if (item == null || item.getType().isAir()) return "§6✦ §fПредмет";
        if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            // Preserve the item's own color palette; only prepend the neutral gold star.
            return "§6✦ §r" + item.getItemMeta().getDisplayName();
        }
        // Keep the existing yellow fallback style for ordinary vanilla drops.
        return "§6✦ §e" + russian(item.getType());
    }

    public static String russian(Material material) {
        return switch (material) {
            case GOLDEN_APPLE -> "Золотое яблоко";
            case ENCHANTED_GOLDEN_APPLE -> "Зачарованное золотое яблоко";
            case DIAMOND -> "Алмаз";
            case DIAMOND_BLOCK -> "Блок алмазов";
            case EMERALD -> "Изумруд";
            case EMERALD_BLOCK -> "Блок изумрудов";
            case NETHERITE_INGOT -> "Незеритовый слиток";
            case NETHERITE_BLOCK -> "Блок незерита";
            case TOTEM_OF_UNDYING -> "Тотем бессмертия";
            case EXPERIENCE_BOTTLE -> "Пузырёк опыта";
            case GOLD_INGOT -> "Золотой слиток";
            case IRON_INGOT -> "Железный слиток";
            case IRON_BLOCK -> "Блок железа";
            case COAL -> "Уголь";
            case REDSTONE -> "Редстоун";
            case LAPIS_LAZULI -> "Лазурит";
            case QUARTZ -> "Незер-кварц";
            case AMETHYST_SHARD -> "Осколок аметиста";
            case ENDER_PEARL -> "Жемчуг Эндера";
            case EGG -> "Яйцо";
            case SLIME_BLOCK -> "Блок слизи";
            case MAGMA_CREAM -> "Сгусток магмы";
            case COOKED_BEEF -> "Стейк";
            case BREAD -> "Хлеб";
            case CARROT -> "Морковь";
            case POTATO -> "Картофель";
            case LEATHER -> "Кожа";
            case ARROW -> "Стрела";
            case TORCH -> "Факел";
            case OBSIDIAN -> "Обсидиан";
            case ANCIENT_DEBRIS -> "Древние обломки";
            case ELYTRA -> "Элитры";
            case DRAGON_BREATH -> "Драконье дыхание";
            case SHULKER_SHELL -> "Панцирь шалкера";
            case SPAWNER -> "Спавнер";
            case CREEPER_SPAWN_EGG -> "Яйцо призыва крипера";
            case SKELETON_SPAWN_EGG -> "Яйцо призыва скелета";
            case ZOMBIE_SPAWN_EGG -> "Яйцо призыва зомби";
            case SPIDER_SPAWN_EGG -> "Яйцо призыва паука";
            case STRAY_SPAWN_EGG -> "Яйцо призыва зимогора";
            case SLIME_SPAWN_EGG -> "Яйцо призыва слизня";
            case HUSK_SPAWN_EGG -> "Яйцо призыва кадавра";
            case BOGGED_SPAWN_EGG -> "Яйцо призыва болотника";
            case SNIFFER_SPAWN_EGG -> "Яйцо призыва нюхача";
            case VINDICATOR_SPAWN_EGG -> "Яйцо призыва поборника";
            case PILLAGER_SPAWN_EGG -> "Яйцо призыва разбойника";
            case IRON_GOLEM_SPAWN_EGG -> "Яйцо призыва железного голема";
            case ENDERMAN_SPAWN_EGG -> "Яйцо призыва эндермена";
            case WITCH_SPAWN_EGG -> "Яйцо призыва ведьмы";
            case ZOMBIE_VILLAGER_SPAWN_EGG -> "Яйцо призыва зомби-жителя";
            case VILLAGER_SPAWN_EGG -> "Яйцо призыва жителя";
            case EVOKER_SPAWN_EGG -> "Яйцо призыва заклинателя";
            case WITHER_SKELETON_SPAWN_EGG -> "Яйцо призыва визер-скелета";
            case BLAZE_SPAWN_EGG -> "Яйцо призыва ифрита";
            case PARCHED_SPAWN_EGG -> "Яйцо призыва иссушённого";
            case COAST_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Берег»";
            case SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Дозорный»";
            case DUNE_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Дюны»";
            case TIDE_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Прилив»";
            case WARD_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Обитель»";
            case SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE -> "Кузнечный шаблон «Тишина»";
            case POTION -> "Зелье";
            case SPLASH_POTION -> "Взрывное зелье";
            case IRON_HELMET -> "Железный шлем";
            case IRON_CHESTPLATE -> "Железный нагрудник";
            case IRON_LEGGINGS -> "Железные поножи";
            case IRON_BOOTS -> "Железные ботинки";
            case DIAMOND_HELMET -> "Алмазный шлем";
            case DIAMOND_CHESTPLATE -> "Алмазный нагрудник";
            case DIAMOND_LEGGINGS -> "Алмазные поножи";
            case DIAMOND_BOOTS -> "Алмазные ботинки";
            case IRON_SWORD -> "Железный меч";
            case IRON_PICKAXE -> "Железная кирка";
            case IRON_AXE -> "Железный топор";
            case IRON_SHOVEL -> "Железная лопата";
            case DIAMOND_SWORD -> "Алмазный меч";
            case DIAMOND_PICKAXE -> "Алмазная кирка";
            case DIAMOND_AXE -> "Алмазный топор";
            case DIAMOND_SHOVEL -> "Алмазная лопата";
            case NETHERITE_SWORD -> "Незеритовый меч";
            case NETHERITE_CHESTPLATE -> "Незеритовый нагрудник";
            case NETHERITE_PICKAXE -> "Незеритовая кирка";
            case GOLDEN_CARROT -> "Золотая морковь";
            case ENCHANTED_BOOK -> "Зачарованная книга";
            case PLAYER_HEAD -> "Голова игрока";
            case BLACK_SHULKER_BOX -> "Чёрный шалкеровый ящик";
            case OAK_LOG -> "Дубовое бревно";
            case STONE -> "Камень";
            default -> material.name().toLowerCase(Locale.ROOT).replace('_', ' ');
        };
    }
}
