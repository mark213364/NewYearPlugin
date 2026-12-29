package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import ru.example.newyear.CustomEnchantmentManager;
import ru.example.newyear.util.GuiStyle;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.TextUtil;

import java.util.*;

public class EnchantmentGUI {
    private static final int[] SLOTS = {10,11,12,13,14,15,16,19,20,21,22,23,24,25};
    private record Entry(String id, String name, String description, String levels, Material icon, boolean custom) {}
    private record Vanilla(String key, String name, String description, int max, Material icon) {}

    private static final List<Vanilla> VANILLA = List.of(
            new Vanilla("protection","Защита","Снижает входящий урон.",4,Material.IRON_CHESTPLATE),
            new Vanilla("fire_protection","Огнеупорность","Снижает урон от огня и лавы.",4,Material.MAGMA_CREAM),
            new Vanilla("blast_protection","Взрывоустойчивость","Снижает урон и отбрасывание от взрывов.",4,Material.TNT),
            new Vanilla("projectile_protection","Защита от снарядов","Снижает урон от стрел и других снарядов.",4,Material.ARROW),
            new Vanilla("feather_falling","Невесомость","Снижает урон от падения.",4,Material.FEATHER),
            new Vanilla("thorns","Шипы","С шансом наносит урон атакующему.",3,Material.CACTUS),
            new Vanilla("respiration","Подводное дыхание","Увеличивает время дыхания под водой.",3,Material.TURTLE_HELMET),
            new Vanilla("aqua_affinity","Подводник","Ускоряет добычу блоков под водой.",1,Material.PRISMARINE_SHARD),
            new Vanilla("depth_strider","Подводная ходьба","Увеличивает скорость передвижения под водой.",3,Material.DIAMOND_BOOTS),
            new Vanilla("frost_walker","Ледоход","Превращает воду под ногами в тонкий лёд.",2,Material.PACKED_ICE),
            new Vanilla("soul_speed","Скорость души","Ускоряет ходьбу по песку и почве душ.",3,Material.SOUL_SOIL),
            new Vanilla("swift_sneak","Проворство","Увеличивает скорость передвижения крадучись.",3,Material.SCULK),
            new Vanilla("sharpness","Острота","Увеличивает урон по большинству целей.",5,Material.IRON_SWORD),
            new Vanilla("smite","Небесная кара","Увеличивает урон по нежити.",5,Material.ZOMBIE_HEAD),
            new Vanilla("bane_of_arthropods","Бич членистоногих","Увеличивает урон по членистоногим.",5,Material.SPIDER_EYE),
            new Vanilla("knockback","Отдача","Увеличивает отбрасывание противника.",2,Material.STICK),
            new Vanilla("fire_aspect","Заговор огня","Поджигает поражённую цель.",2,Material.FIRE_CHARGE),
            new Vanilla("looting","Добыча","Увеличивает количество и шанс редких дропов мобов.",3,Material.RABBIT_FOOT),
            new Vanilla("sweeping_edge","Разящий клинок","Увеличивает урон размашистой атаки.",3,Material.IRON_SWORD),
            new Vanilla("efficiency","Эффективность","Ускоряет добычу блоков.",5,Material.DIAMOND_PICKAXE),
            new Vanilla("silk_touch","Шёлковое касание","Позволяет добывать блоки в исходном виде.",1,Material.COBWEB),
            new Vanilla("unbreaking","Прочность","Снижает вероятность потери прочности.",3,Material.ANVIL),
            new Vanilla("fortune","Удача","Увеличивает количество выпадений из некоторых блоков.",3,Material.EMERALD),
            new Vanilla("power","Сила","Увеличивает урон стрел.",5,Material.BOW),
            new Vanilla("punch","Откидывание","Увеличивает отбрасывание стрелой.",2,Material.ARROW),
            new Vanilla("flame","Воспламенение","Поджигает цель при попадании стрелы.",1,Material.FLINT_AND_STEEL),
            new Vanilla("infinity","Бесконечность","Позволяет стрелять обычными стрелами без расхода.",1,Material.SPECTRAL_ARROW),
            new Vanilla("multishot","Тройной выстрел","Выпускает три стрелы одновременно.",1,Material.CROSSBOW),
            new Vanilla("piercing","Пронзатель","Стрелы арбалета проходят сквозь несколько целей.",4,Material.TIPPED_ARROW),
            new Vanilla("quick_charge","Быстрая перезарядка","Уменьшает время перезарядки арбалета.",3,Material.CROSSBOW),
            new Vanilla("loyalty","Верность","Возвращает брошенный трезубец.",3,Material.TRIDENT),
            new Vanilla("impaling","Пронзание","Увеличивает урон трезубца по водным целям.",5,Material.TRIDENT),
            new Vanilla("riptide","Тягун","Перемещает игрока вместе с брошенным трезубцем в воде или под дождём.",3,Material.TRIDENT),
            new Vanilla("channeling","Громовержец","Призывает молнию при попадании трезубцем во время грозы.",1,Material.LIGHTNING_ROD),
            new Vanilla("density","Плотность","Увеличивает урон булавы при падении.",5,Material.MACE),
            new Vanilla("breach","Проб breaching","Снижает эффективность брони цели.",4,Material.IRON_CHESTPLATE),
            new Vanilla("wind_burst","Порыв ветра","Подбрасывает владельца после удара булавой.",3,Material.WIND_CHARGE),
            new Vanilla("mending","Починка","Восстанавливает прочность предмета за опыт.",1,Material.EXPERIENCE_BOTTLE),
            new Vanilla("luck_of_the_sea","Морская удача","Увеличивает шанс ценной добычи при рыбалке.",3,Material.FISHING_ROD),
            new Vanilla("lure","Приманка","Уменьшает ожидание поклёвки.",3,Material.COD),
            new Vanilla("curse_of_vanishing","Проклятие утраты","Предмет исчезает после смерти владельца.",1,Material.SKELETON_SKULL),
            new Vanilla("curse_of_binding","Проклятие несъёмности","Надетую броню нельзя снять обычным способом.",1,Material.ENCHANTED_BOOK)
    );

    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Inventory, List<Entry>> pages = new WeakHashMap<>();
    private final Map<Inventory, Integer> pageNumbers = new WeakHashMap<>();

    public EnchantmentGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public void open(Player player) { openPage(player, 0); }

    private List<Entry> entries() {
        List<Entry> result = new ArrayList<>();
        for (CustomEnchantmentManager.Enchant enchant : plugin.getCustomEnchantmentManager().all()) {
            result.add(new Entry(enchant.id(), enchant.name(), enchant.description(), enchant.levels(),
                    icon(enchant.id()), true));
        }
        for (Vanilla enchant : VANILLA) {
            int max = Math.max(1, plugin.getEnchantmentsConfig().getInt(
                    "vanilla-enchants." + enchant.key() + ".max-level", enchant.max()));
            result.add(new Entry("vanilla:" + enchant.key(), enchant.name(), enchant.description(),
                    "I–" + roman(max), enchant.icon(), false));
        }
        return result;
    }

    private void openPage(Player player, int pageNumber) {
        List<Entry> all = entries();
        int pageCount = Math.max(1, (all.size() + SLOTS.length - 1) / SLOTS.length);
        int pageIndex = Math.max(0, Math.min(pageCount - 1, pageNumber));
        Inventory inv = Bukkit.createInventory(null, 54, TextUtil.gradient("✦ Книга зачарований ✦", 0x55E7FF, 0xA56BFF));
        GuiStyle.fill(inv);
        List<Entry> pageEntries = new ArrayList<>();
        int start = pageIndex * SLOTS.length;
        for (int i = 0; i < SLOTS.length && start + i < all.size(); i++) {
            Entry enchant = all.get(start + i);
            ItemStack icon = new ItemStack(enchant.icon());
            ItemMeta meta = icon.getItemMeta();
            if (meta != null) {
                List<String> lore = new ArrayList<>();
                lore.add("§7" + enchant.description());
                lore.add("§7Уровни: §f" + enchant.levels());
                lore.add(enchant.custom() ? "§7Тип: §dОсобое зачарование" : "§7Тип: §bВанильное зачарование");
                if (enchant.custom()) {
                    double chance = Math.max(0.0, Math.min(0.20,
                            plugin.getEnchantmentsConfig().getDouble("enchants." + enchant.id() + ".chance", 0.10)));
                    lore.add("§7Шанс со стола: §f" + Math.round(chance * 100) + "%");
                } else {
                    lore.add("§7Источник: §fСтандартная механика Minecraft");
                }
                lore.add("§8");
                lore.add(enchant.custom() ? "§eВыпадает при зачаровании на столе." : "§eОбычное зачарование Minecraft.");
                meta.setDisplayName(TextUtil.gradient("✦ " + enchant.name(), 0x55E7FF, 0xA56BFF));
                meta.setLore(lore);
                icon.setItemMeta(meta);
            }
            inv.setItem(SLOTS[i], icon);
            pageEntries.add(enchant);
        }
        ItemStack info = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta infoMeta = info.getItemMeta();
        if (infoMeta != null) {
            infoMeta.setDisplayName("§eКак пользоваться");
            infoMeta.setLore(List.of("§7Книга показывает особые и ванильные чары.",
                    "§7Особые чары имеют индивидуальный шанс выпадения.",
                    "§7Страниц: §f" + (pageIndex + 1) + "/" + pageCount));
            info.setItemMeta(infoMeta);
        }
        inv.setItem(4, info);
        if (pageIndex > 0) inv.setItem(48, named(Material.ARROW, "§e← Предыдущая страница"));
        inv.setItem(49, named(Material.BARRIER, "§cЗакрыть"));
        if (pageIndex + 1 < pageCount) inv.setItem(50, named(Material.ARROW, "§eСледующая страница →"));
        inventories.add(inv);
        pages.put(inv, pageEntries);
        pageNumbers.put(inv, pageIndex);
        player.openInventory(inv);
    }

    private ItemStack named(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) { meta.setDisplayName(name); item.setItemMeta(meta); }
        return item;
    }

    private Material icon(String id) {
        return switch (id) {
            case "bulldozer" -> Material.DIAMOND_PICKAXE;
            case "magnet" -> Material.COMPASS;
            case "autosmelt" -> Material.FURNACE;
            case "lumberjack" -> Material.DIAMOND_AXE;
            case "pinger" -> Material.AMETHYST_SHARD;
            case "vampirism" -> Material.REDSTONE;
            case "poison" -> Material.SPIDER_EYE;
            case "detection" -> Material.ENDER_EYE;
            case "oxidation" -> Material.COPPER_INGOT;
            case "experienced" -> Material.EXPERIENCE_BOTTLE;
            case "stupor", "power", "corkscrew" -> Material.MACE;
            case "attraction" -> Material.LEAD;
            case "scout", "return" -> Material.TRIDENT;
            case "sniper" -> Material.BOW;
            case "demolition" -> Material.TNT;
            case "jumper" -> Material.RABBIT_FOOT;
            case "lavawalker" -> Material.MAGMA_CREAM;
            case "web" -> Material.COBWEB;
            default -> Material.ENCHANTED_BOOK;
        };
    }

    private String roman(int number) {
        String[] numerals = {"","I","II","III","IV","V","VI","VII","VIII","IX","X"};
        return number >= 0 && number < numerals.length ? numerals[number] : String.valueOf(number);
    }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    public void handleClick(Player player, Inventory inv, int slot) {
        int page = pageNumbers.getOrDefault(inv, 0);
        if (slot == 49) { player.closeInventory(); return; }
        if (slot == 48 && page > 0) { openPage(player, page - 1); return; }
        List<Entry> all = entries();
        int pageCount = Math.max(1, (all.size() + SLOTS.length - 1) / SLOTS.length);
        if (slot == 50 && page + 1 < pageCount) { openPage(player, page + 1); return; }
        int index = -1;
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) index = i;
        List<Entry> pageEntries = pages.get(inv);
        if (index < 0 || pageEntries == null || index >= pageEntries.size()) return;
        Entry entry = pageEntries.get(index);
        if (entry.custom()) {
            double chance = Math.max(0.0, Math.min(0.20,
                    plugin.getEnchantmentsConfig().getDouble("enchants." + entry.id() + ".chance", 0.10)));
            player.sendMessage("§d✦ §f" + entry.name() + " §7может выпасть со стола с шансом §f"
                    + Math.round(chance * 100) + "%§7. Зачаруйте подходящий предмет на столе.");
        } else {
            player.sendMessage("§b✦ §f" + entry.name() + " §7— ванильное зачарование Minecraft. Максимальный уровень: §f" + entry.levels() + "§7.");
        }
    }
}
