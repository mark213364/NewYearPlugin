package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.inventory.meta.Damageable;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;
import ru.example.newyear.util.TextUtil;
import ru.example.newyear.util.ItemStyle;
import java.util.concurrent.ThreadLocalRandom;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CustomEnchantmentManager implements Listener {
    public record Enchant(String id, String name, String description, String levels, String color,
                          Set<Material> tools) {}

    private final NewYearPlugin plugin;
    private final NamespacedKey key;
    private final NamespacedKey specialToolKey;
    private final NamespacedKey enchantPaletteKey;
    private final Set<UUID> processing = new HashSet<>();
    private final Map<String, Enchant> enchants = new LinkedHashMap<>();
    private final Map<UUID, Long> pingerCooldown = new ConcurrentHashMap<>();
    private org.bukkit.scheduler.BukkitTask pingerTask;

    public CustomEnchantmentManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "custom_enchants");
        this.specialToolKey = new NamespacedKey(plugin, "special_tool");
        this.enchantPaletteKey = new NamespacedKey(plugin, "enchant_color_palette");
        registerDefaults();
        pingerTask = Bukkit.getScheduler().runTaskTimer(plugin, this::checkPingers, 20L, 20L);
    }

    private void registerDefaults() {
        enchants.put("bulldozer", new Enchant("bulldozer", "Бульдозер", "Копает область 3×3 вокруг блока.", "I–II", "55E7FF",
                Set.of(Material.WOODEN_PICKAXE, Material.STONE_PICKAXE, Material.IRON_PICKAXE, Material.GOLDEN_PICKAXE, Material.DIAMOND_PICKAXE, Material.NETHERITE_PICKAXE)));
        enchants.put("magnet", new Enchant("magnet", "Магнит", "Сразу помещает ценные ресурсы в инвентарь, остальные предметы притягивает к владельцу.", "I", "65D6A6", Set.of(Material.values())));
        enchants.put("autosmelt", new Enchant("autosmelt", "Автоплавка", "Автоматически переплавляет добытые руды.", "I", "FF9B55",
                Set.of(Material.WOODEN_PICKAXE, Material.STONE_PICKAXE, Material.IRON_PICKAXE, Material.GOLDEN_PICKAXE, Material.DIAMOND_PICKAXE, Material.NETHERITE_PICKAXE)));
        enchants.put("lumberjack", new Enchant("lumberjack", "Дровосек", "Срубает соединённое дерево целиком.", "I", "B4E36D",
                Set.of(Material.WOODEN_AXE, Material.STONE_AXE, Material.IRON_AXE, Material.GOLDEN_AXE, Material.DIAMOND_AXE, Material.NETHERITE_AXE)));
        enchants.put("pinger", new Enchant("pinger", "Пингер", "Предупреждает о низкой прочности инструмента.", "I", "D6A7FF", Set.of(Material.values())));
        enchants.put("vampirism", new Enchant("vampirism", "Вампиризм", "С шансом восстанавливает здоровье владельца при попадании по цели.", "I–II", "E85B78", Set.of(Material.values())));
        enchants.put("poison", new Enchant("poison", "Яд", "С шансом накладывает отравление на поражённую цель.", "I–III", "73C65B", Set.of(Material.values())));
        enchants.put("detection", new Enchant("detection", "Детекция", "С шансом подсвечивает поражённую цель эффектом свечения.", "I–III", "F5D76E", Set.of(Material.values())));
        enchants.put("oxidation", new Enchant("oxidation", "Окисление", "Ускоряет износ надетой на противнике брони при попадании.", "I–III", "B87948", Set.of(Material.values())));
        enchants.put("experienced", new Enchant("experienced", "Опытный", "Увеличивает количество опыта за добычу блока.", "I–III", "56D9C2", Set.of(Material.values())));
        enchants.put("stupor", new Enchant("stupor", "Ступор", "Удар булавой в падении замедляет ближайших противников ниже владельца.", "I–III", "9B82D8", Set.of(Material.values())));
        enchants.put("attraction", new Enchant("attraction", "Притяжение", "При попадании притягивает цель к владельцу.", "I–III", "66B9E8", Set.of(Material.values())));
        enchants.put("scout", new Enchant("scout", "Скаут", "При попадании трезубца в блок рывком перемещает владельца к нему.", "I–III", "69D7C2", Set.of(Material.values())));
        enchants.put("sniper", new Enchant("sniper", "Снайпер", "Увеличивает скорость полёта стрел.", "I–III", "A7C9FF", Set.of(Material.values())));
        enchants.put("demolition", new Enchant("demolition", "Подрывник", "С шансом создаёт небольшой взрыв при попадании снаряда; блоки не повреждаются.", "I–III", "F08A48", Set.of(Material.values())));
        enchants.put("jumper", new Enchant("jumper", "Попрыгун", "Усиливает прыжок при ношении зачарованных ботинок.", "I–III", "C8E86A", Set.of(Material.values())));
        enchants.put("lavawalker", new Enchant("lavawalker", "Лаваход", "Временно создаёт безопасную обсидиановую поверхность над лавой.", "I–II", "FF9C43", Set.of(Material.values())));
        enchants.put("web", new Enchant("web", "Паутина", "Копает соединённые блоки того же типа одной жилой.", "I–III", "C4C4D8", Set.of(Material.values())));
        enchants.put("corkscrew", new Enchant("corkscrew", "Штопор", "При удержании булавы во время падения замедляет снижение.", "I–III", "6DC6D1", Set.of(Material.values())));
        enchants.put("power", new Enchant("power", "Мощность", "Увеличивает износ брони противника при ударе булавой.", "I–III", "E7B84C", Set.of(Material.values())));
        enchants.put("return", new Enchant("return", "Возвращение", "С шансом возвращает брошенный трезубец владельцу.", "I–III", "72B8FF", Set.of(Material.values())));
    }

    public ItemStack createMegaBulldozer() {
        ItemStack item = new ItemStack(Material.NETHERITE_PICKAXE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ItemStyle.boldGradient("[★] Мега-Бульдозер", 3));
        meta.setLore(List.of("§8✦ §6Мега-Бульдозер", "§7Вскапывает область 9×9×5.", "§cНе разрушает бедрок.", "§cНе подлежит починке."));
        meta.getPersistentDataContainer().set(specialToolKey, PersistentDataType.STRING, "mega_bulldozer");
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, "mega_bulldozer:1");
        meta.setUnbreakable(false);
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createGodsTouch() {
        ItemStack item = new ItemStack(Material.GOLDEN_PICKAXE);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ItemStyle.boldGradient("[★] Божье Касание", 6));
        meta.setLore(List.of("§8✦ §dБожье Касание", "§7Позволяет добыть один спавнер.", "§cПосле добычи спавнера кирка исчезнет.", "§cНе может разрушать бедрок."));
        meta.getPersistentDataContainer().set(specialToolKey, PersistentDataType.STRING, "gods_touch");
        item.setItemMeta(meta);
        return item;
    }

    private String specialTool(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return "";
        return item.getItemMeta().getPersistentDataContainer().getOrDefault(specialToolKey, PersistentDataType.STRING, "");
    }

    public Collection<Enchant> all() { return Collections.unmodifiableCollection(enchants.values()); }

    public int level(ItemStack item, String id) {
        if (item == null || !item.hasItemMeta()) return 0;
        String raw = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (raw == null) return 0;
        for (String part : raw.split(",")) {
            String[] pair = part.split(":", 2);
            if (pair.length == 2 && pair[0].equalsIgnoreCase(id)) {
                try { return Integer.parseInt(pair[1]); } catch (NumberFormatException ignored) { return 0; }
            }
        }
        return 0;
    }

    public boolean apply(Player player, String id) {
        Enchant enchant = enchants.get(id);
        ItemStack item = player.getInventory().getItemInMainHand();
        if (enchant == null || item.getType().isAir()) return false;
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enabled", true)) { player.sendMessage("§cОсобые зачарования отключены."); return false; }
        if (!supports(id, item.getType())) return false;
        if (id.equals("bulldozer") && item.getType().name().contains("PICKAXE") == false) return false;
        if (id.equals("autosmelt") && !item.getType().name().endsWith("PICKAXE")) return false;
        if (id.equals("lumberjack") && !item.getType().name().endsWith("AXE")) return false;
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants." + id + ".enabled", true)) { player.sendMessage("§cЭто зачарование отключено в настройках."); return false; }
        int max = Math.max(1, plugin.getEnchantmentsConfig().getInt("enchants." + id + ".max-level", id.equals("bulldozer") ? 2 : 1));
        if (level(item, id) >= max) {
            player.sendMessage("§cЭто зачарование уже имеет максимальный уровень.");
            return false;
        }
        ItemMeta meta = item.getItemMeta();
        Map<String, Integer> current = new LinkedHashMap<>();
        String raw = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (raw != null) for (String part : raw.split(",")) {
            String[] pair = part.split(":", 2);
            if (pair.length == 2) try { current.put(pair[0], Integer.parseInt(pair[1])); } catch (NumberFormatException ignored) {}
        }
        current.put(id, current.getOrDefault(id, 0) + 1);
        StringJoiner joined = new StringJoiner(",");
        current.forEach((name, lvl) -> joined.add(name + ":" + lvl));
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, joined.toString());
        item.setItemMeta(meta);
        updateUnifiedEnchantmentLore(item);
        player.sendMessage("§aДобавлено зачарование: " + TextUtil.gradient(enchant.name(), 0x55E7FF, 0xA56BFF) + " §7" + roman(current.get(id)));
        if (plugin.getProgressManager() != null) plugin.getProgressManager().addStat(player, "enchants_applied", 1);
        return true;
    }

    public boolean supports(String id, Material material) {
        Enchant e = enchants.get(id);
        if (e == null) return false;
        String name = material.name();
        if (id.equals("magnet") || id.equals("pinger") || id.equals("experienced"))
            return name.endsWith("PICKAXE") || name.endsWith("AXE") || name.endsWith("SHOVEL") || name.endsWith("HOE");
        if (id.equals("vampirism") || id.equals("poison") || id.equals("detection") || id.equals("oxidation") || id.equals("attraction") || id.equals("power") || id.equals("stupor"))
            return name.endsWith("_SWORD") || material == Material.TRIDENT || material == Material.MACE;
        if (id.equals("sniper") || id.equals("demolition")) return material == Material.BOW || material == Material.CROSSBOW;
        if (id.equals("scout") || id.equals("return")) return material == Material.TRIDENT;
        if (id.equals("jumper") || id.equals("lavawalker")) return name.endsWith("_BOOTS");
        if (id.equals("corkscrew")) return material == Material.MACE;
        if (id.equals("web")) return name.endsWith("PICKAXE");
        return e.tools().contains(material);
    }


    @EventHandler(ignoreCancelled = true)
    public void onEnchantTable(EnchantItemEvent event) {
        if (!plugin.getEnchantmentsConfig().getBoolean("enabled", true)
                || !plugin.getEnchantmentsConfig().getBoolean("table-drops.enabled", true)) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType().isAir()) return;
        if (specialTool(item).equals("mega_bulldozer")) event.getEnchantsToAdd().remove(Enchantment.MENDING);

        List<String> obtained = new ArrayList<>();
        for (Enchant enchant : enchants.values()) {
            String id = enchant.id();
            // These exceptional enchantments are deliberately never table drops.
            if (id.equals("mega_bulldozer") || id.equals("gods_touch")) continue;
            if (!plugin.getEnchantmentsConfig().getBoolean("enchants." + id + ".enabled", true)
                    || !supports(id, item.getType()) || level(item, id) > 0) continue;
            double chance = plugin.getEnchantmentsConfig().getDouble("enchants." + id + ".chance", 0.10);
            chance = Math.max(0.0, Math.min(0.20, chance));
            if (chance <= 0.0 || Math.random() >= chance) continue;

            int tableMaxLevel = Math.max(1, Math.min(2, plugin.getEnchantmentsConfig().getInt(
                    "enchants." + id + ".table-max-level", 1)));
            int rolledLevel = tableMaxLevel > 1 && Math.random() < 0.20 ? 2 : 1;
            addRolledEnchant(item, id, rolledLevel);
            obtained.add(enchant.name() + " " + roman(rolledLevel));
        }
        if (!obtained.isEmpty()) {
            event.getEnchanter().sendMessage("§d✦ Особые зачарования со стола: §f" + String.join("§7, §f", obtained));
        }
    }

    private void addRolledEnchant(ItemStack item, String id, int rolledLevel) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        Map<String, Integer> current = new LinkedHashMap<>();
        String raw = meta.getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (raw != null) for (String part : raw.split(",")) {
            String[] pair = part.split(":", 2);
            if (pair.length == 2) try { current.put(pair[0], Integer.parseInt(pair[1])); } catch (NumberFormatException ignored) {}
        }
        current.put(id, Math.min(rolledLevel, Math.max(1, plugin.getEnchantmentsConfig().getInt("enchants." + id + ".max-level", 1))));
        StringJoiner joined = new StringJoiner(",");
        current.forEach((name, lvl) -> joined.add(name + ":" + lvl));
        meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, joined.toString());
        item.setItemMeta(meta);
        updateUnifiedEnchantmentLore(item);
    }


    private Map<Enchantment, Integer> readEnchantments(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return new LinkedHashMap<>();
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta book) return new LinkedHashMap<>(book.getStoredEnchants());
        return new LinkedHashMap<>(item.getEnchantments());
    }

    private void writeEnchantments(ItemStack item, Map<Enchantment, Integer> values) {
        if (item == null || item.getType().isAir()) return;
        ItemMeta meta = item.getItemMeta();
        if (meta instanceof EnchantmentStorageMeta book) {
            for (Enchantment enchantment : new ArrayList<>(book.getStoredEnchants().keySet())) {
                book.removeStoredEnchant(enchantment);
            }
            values.forEach((enchantment, level) -> book.addStoredEnchant(enchantment, level, true));
            item.setItemMeta(book);
            return;
        }
        for (Enchantment enchantment : new ArrayList<>(item.getEnchantments().keySet())) {
            item.removeEnchantment(enchantment);
        }
        values.forEach((enchantment, level) -> item.addUnsafeEnchantment(enchantment, level));
    }

    private int configuredVanillaMaximum(Enchantment enchantment) {
        String path = "vanilla-enchants." + enchantment.getKey().getKey() + ".max-level";
        return Math.max(1, plugin.getEnchantmentsConfig().getInt(path, enchantment.getMaxLevel()));
    }

    private Map<String, Integer> readCustomEnchantments(ItemStack item) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (item == null || !item.hasItemMeta()) return result;
        String raw = item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
        if (raw == null || raw.isBlank()) return result;
        for (String part : raw.split(",")) {
            String[] pair = part.split(":", 2);
            if (pair.length == 2) {
                try { result.put(pair[0], Integer.parseInt(pair[1])); }
                catch (NumberFormatException ignored) { }
            }
        }
        return result;
    }

    private void writeCustomEnchantments(ItemStack item, Map<String, Integer> values) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        StringJoiner joined = new StringJoiner(",");
        values.forEach((id, level) -> joined.add(id + ":" + level));
        if (values.isEmpty()) meta.getPersistentDataContainer().remove(key);
        else meta.getPersistentDataContainer().set(key, PersistentDataType.STRING, joined.toString());

        item.setItemMeta(meta);
        updateUnifiedEnchantmentLore(item);
    }

    public void refreshEnchantmentLore(ItemStack item) {
        updateUnifiedEnchantmentLore(item);
    }

    private void updateUnifiedEnchantmentLore(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        List<String> lore = meta.hasLore() && meta.getLore() != null
                ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
        lore.removeIf(line -> line.startsWith("§8✦ ") && !line.contains("Мега-Бульдозер") && !line.contains("Божье Касание"));
        Map<Enchantment, Integer> vanilla = readEnchantments(item);
        Map<String, Integer> custom = readCustomEnchantments(item);
        boolean hasAnyEnchant = !vanilla.isEmpty() || !custom.isEmpty();
        int palette = -1;
        if (hasAnyEnchant) {
            Integer stored = meta.getPersistentDataContainer().get(enchantPaletteKey, PersistentDataType.INTEGER);
            if (stored == null || stored < 0 || stored >= ItemStyle.paletteCount()) {
                stored = ThreadLocalRandom.current().nextInt(ItemStyle.paletteCount());
                meta.getPersistentDataContainer().set(enchantPaletteKey, PersistentDataType.INTEGER, stored);
            }
            palette = stored;
        }
        final int selectedPalette = palette;
        vanilla.entrySet().stream()
                .sorted(Comparator.comparing(entry -> entry.getKey().getKey().getKey()))
                .forEach(entry -> lore.add("§8✦ " + ItemStyle.boldGradient(
                        vanillaName(entry.getKey()) + " " + roman(entry.getValue()), selectedPalette)));
        if (isEquipmentForCustomLore(item.getType()) || item.getType() == Material.ENCHANTED_BOOK) {
            custom.forEach((id, level) -> {
                Enchant enchant = enchants.get(id);
                if (enchant != null) lore.add("§8✦ " + ItemStyle.boldGradient(
                        enchant.name() + " " + roman(level), selectedPalette));
            });
        }
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.setLore(lore);
        item.setItemMeta(meta);
    }

    private String vanillaName(Enchantment enchantment) {
        return switch (enchantment.getKey().getKey()) {
            case "protection" -> "Защита";
            case "fire_protection" -> "Огнеупорность";
            case "feather_falling" -> "Невесомость";
            case "blast_protection" -> "Взрывоустойчивость";
            case "projectile_protection" -> "Защита от снарядов";
            case "respiration" -> "Подводное дыхание";
            case "aqua_affinity" -> "Подводник";
            case "thorns" -> "Шипы";
            case "depth_strider" -> "Подводная ходьба";
            case "frost_walker" -> "Ледоход";
            case "binding_curse" -> "Проклятие несъёмности";
            case "sharpness" -> "Острота";
            case "smite" -> "Небесная кара";
            case "bane_of_arthropods" -> "Бич членистоногих";
            case "knockback" -> "Отдача";
            case "fire_aspect" -> "Заговор огня";
            case "looting" -> "Добыча";
            case "sweeping_edge" -> "Разящий клинок";
            case "efficiency" -> "Эффективность";
            case "silk_touch" -> "Шёлковое касание";
            case "unbreaking" -> "Прочность";
            case "fortune" -> "Удача";
            case "power" -> "Сила";
            case "punch" -> "Откидывание";
            case "flame" -> "Воспламенение";
            case "infinity" -> "Бесконечность";
            case "luck_of_the_sea" -> "Морская удача";
            case "lure" -> "Приманка";
            case "loyalty" -> "Верность";
            case "impaling" -> "Пронзатель";
            case "riptide" -> "Тягун";
            case "channeling" -> "Громовержец";
            case "multishot" -> "Тройной выстрел";
            case "quick_charge" -> "Быстрая перезарядка";
            case "piercing" -> "Пронзание";
            case "mending" -> "Починка";
            case "vanishing_curse" -> "Проклятие утраты";
            case "soul_speed" -> "Скорость души";
            case "swift_sneak" -> "Проворство";
            case "density" -> "Плотность";
            case "breach" -> "Пробитие";
            case "wind_burst" -> "Порыв ветра";
            default -> enchantment.getKey().getKey();
        };
    }

    @EventHandler
    public void onVanillaEnchant(EnchantItemEvent event) {
        ItemStack item = event.getItem();
        Bukkit.getScheduler().runTask(plugin, () -> updateUnifiedEnchantmentLore(item));
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (ItemStack item : player.getInventory().getContents()) updateUnifiedEnchantmentLore(item);
            for (ItemStack item : player.getInventory().getArmorContents()) updateUnifiedEnchantmentLore(item);
            updateUnifiedEnchantmentLore(player.getInventory().getItemInOffHand());
        });
    }

    private boolean isEquipmentForCustomLore(Material material) {
        String name = material.name();
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS")
                || name.endsWith("_SWORD") || name.endsWith("_AXE")
                || name.endsWith("_PICKAXE") || name.endsWith("_SHOVEL")
                || name.endsWith("_HOE") || name.equals("BOW") || name.equals("CROSSBOW")
                || name.equals("TRIDENT") || name.equals("MACE");
    }

    @EventHandler
    public void onPrepareAnvil(PrepareAnvilEvent event) {
        AnvilInventory anvil = event.getInventory();
        ItemStack first = anvil.getItem(0);
        ItemStack second = anvil.getItem(1);
        if (first == null || first.getType().isAir() || second == null || second.getType().isAir()) return;
        if (specialTool(first).equals("mega_bulldozer") && readEnchantments(second).containsKey(Enchantment.MENDING)) {
            event.setResult(null);
            return;
        }

        Map<Enchantment, Integer> combined = readEnchantments(first);
        Map<Enchantment, Integer> incoming = readEnchantments(second);
        boolean hasCustom = !readCustomEnchantments(first).isEmpty()
                || !readCustomEnchantments(second).isEmpty();
        if (combined.isEmpty() && incoming.isEmpty() && !hasCustom) return;

        ItemStack result = event.getResult() != null ? event.getResult().clone() : first.clone();
        for (Map.Entry<Enchantment, Integer> entry : incoming.entrySet()) {
            Enchantment enchantment = entry.getKey();
            if (result.getType() != Material.ENCHANTED_BOOK && !enchantment.canEnchantItem(result)) continue;
            int left = combined.getOrDefault(enchantment, 0);
            int right = entry.getValue();
            int level = left == right && left > 0 ? left + 1 : Math.max(left, right);
            combined.put(enchantment, Math.min(configuredVanillaMaximum(enchantment), level));
        }
        for (Map.Entry<Enchantment, Integer> entry : combined.entrySet()) {
            entry.setValue(Math.min(configuredVanillaMaximum(entry.getKey()), entry.getValue()));
        }
        writeEnchantments(result, combined);

        Map<String, Integer> custom = readCustomEnchantments(first);
        Map<String, Integer> incomingCustom = readCustomEnchantments(second);
        incomingCustom.forEach((id, right) -> {
            if (!supports(id, result.getType())) return;
            int left = custom.getOrDefault(id, 0);
            int level = left == right && left > 0 ? left + 1 : Math.max(left, right);
            int maximum = Math.max(1, plugin.getEnchantmentsConfig().getInt(
                    "enchants." + id + ".max-level", id.equals("bulldozer") ? 2 : 1));
            custom.put(id, Math.min(maximum, level));
        });
        writeCustomEnchantments(result, custom);

        event.setResult(result);
        anvil.setRepairCost(Math.max(1, anvil.getRepairCost()));
        anvil.setMaximumRepairCost(1000);
    }

    private String roman(int level) {
        if (level <= 0) return "0";
        String[] numerals = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
        if (level < numerals.length) return numerals[level];
        StringBuilder value = new StringBuilder();
        while (level >= 10) { value.append("X"); level -= 10; }
        if (level > 0) value.append(numerals[level]);
        return value.toString();
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enabled", true)) return;
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        UUID uuid = player.getUniqueId();
        if (processing.contains(uuid)) return;

        String special = specialTool(tool);
        Block center = event.getBlock();
        if (special.equals("gods_touch")) {
            if (!(center.getState() instanceof org.bukkit.block.CreatureSpawner)) {
                event.setCancelled(true);
                player.sendMessage("§cБожье Касание может добыть только спавнер.");
                return;
            }
            event.setCancelled(true);
            center.setType(Material.AIR, false);
            center.getWorld().dropItemNaturally(center.getLocation(), new ItemStack(Material.SPAWNER));
            tool.setAmount(0);
            player.sendMessage("§d✦ Божье Касание использовано. Кирка исчезла.");
            return;
        }
        if (special.equals("mega_bulldozer") && tool.getType() == Material.NETHERITE_PICKAXE) {
            event.setCancelled(true);
            processing.add(uuid);
            try {
                Vector direction = player.getEyeLocation().getDirection();
                boolean verticalPlane = Math.abs(direction.getY()) > 0.65;
                for (int depth = -2; depth <= 2; depth++) {
                    for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++) {
                        Block target = verticalPlane ? center.getRelative(a, depth, b)
                                : Math.abs(direction.getX()) > Math.abs(direction.getZ())
                                ? center.getRelative(depth, a, b) : center.getRelative(a, b, depth);
                        if (!isSafeToMine(target)) continue;
                        breakWithCustomDrops(target, player, tool);
                    }
                }
            } finally { processing.remove(uuid); }
            return;
        }

        int bulldozer = plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants.bulldozer.enabled", true) ? level(tool, "bulldozer") : 0;
        if (bulldozer > 0 && level(tool, "web") <= 0 && tool.getType().name().endsWith("PICKAXE") && !center.getType().isAir()) {
            event.setCancelled(true);
            processing.add(uuid);
            try {
                if (bulldozer == 1) {
                    // Bulldozer I: 3x3x1 plane, oriented to the player's view.
                    Vector direction = player.getEyeLocation().getDirection();
                    boolean verticalPlane = Math.abs(direction.getY()) > 0.65;
                    for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                        Block target = verticalPlane ? center.getRelative(a, 0, b)
                                : Math.abs(direction.getX()) > Math.abs(direction.getZ())
                                ? center.getRelative(0, a, b) : center.getRelative(a, b, 0);
                        if (!isSafeToMine(target)) continue;
                        breakWithCustomDrops(target, player, tool);
                    }
                } else {
                    // Bulldozer II: full 3x3x3 cube around the mined block.
                    for (int x = -1; x <= 1; x++)
                        for (int y = -1; y <= 1; y++)
                            for (int z = -1; z <= 1; z++) {
                                Block target = center.getRelative(x, y, z);
                                if (!isSafeToMine(target)) continue;
                                breakWithCustomDrops(target, player, tool);
                            }
                }
            } finally { processing.remove(uuid); }
            return;
        }

        if (level(tool, "web") <= 0
                && plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants.autosmelt.enabled", true)
                && level(tool, "autosmelt") > 0 && tool.getType().name().endsWith("PICKAXE")) {
            Material result = smelted(event.getBlock().getType());
            if (result != null) {
                event.setDropItems(false);
                for (ItemStack drop : event.getBlock().getDrops(tool, player)) {
                    int amount = drop.getAmount();
                    if (drop.getType() == Material.RAW_IRON || drop.getType() == Material.RAW_GOLD || drop.getType() == Material.RAW_COPPER
                            || drop.getType() == Material.COPPER_ORE || drop.getType() == Material.IRON_ORE || drop.getType() == Material.GOLD_ORE
                            || drop.getType() == Material.DEEPSLATE_IRON_ORE || drop.getType() == Material.DEEPSLATE_GOLD_ORE
                            || drop.getType() == Material.DEEPSLATE_COPPER_ORE) {
                        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), new ItemStack(result, amount));
                    } else event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), drop);
                }
            }
        }
    }

    /**
     * Shared drop pipeline for area-mining enchantments. Block.breakNaturally()
     * has no player context, so player-based drop events (including Magnet) do not fire.
     */
    public void breakWithCustomDrops(Block block, Player player, ItemStack tool) {
        if (block == null || block.getType().isAir() || block.getType().getHardness() < 0
                || block.isLiquid() || !isSafeToMine(block)) return;
        Material source = block.getType();
        Collection<ItemStack> drops = block.getDrops(tool, player);
        boolean autoSmelt = plugin.getConfigManager().getSettings()
                .getBoolean("custom-enchantments.enabled", true)
                && plugin.getConfigManager().getSettings()
                .getBoolean("custom-enchantments.enchants.autosmelt.enabled", true)
                && level(tool, "autosmelt") > 0 && tool.getType().name().endsWith("PICKAXE");
        boolean magnet = plugin.getConfigManager().getSettings()
                .getBoolean("custom-enchantments.enabled", true)
                && plugin.getConfigManager().getSettings()
                .getBoolean("custom-enchantments.enchants.magnet.enabled", true)
                && level(tool, "magnet") > 0;
        block.setType(Material.AIR, false);
        for (ItemStack drop : drops) {
            if (drop == null || drop.getType().isAir()) continue;
            ItemStack output = drop.clone();
            if (autoSmelt) {
                Material cooked = smeltDrop(output.getType());
                if (cooked != null) output.setType(cooked);
            }
            if (magnet && isMagnetValuable(output.getType())) {
                giveOrDrop(player, block.getLocation(), output);
                continue;
            }
            Item entity = block.getWorld().dropItemNaturally(block.getLocation().add(0.5, 0.5, 0.5), output);
            if (magnet) {
                Vector pull = player.getLocation().add(0, 0.8, 0).toVector()
                        .subtract(entity.getLocation().toVector());
                if (pull.lengthSquared() > 0.01) entity.setVelocity(pull.normalize().multiply(0.65));
            }
        }
    }

    private Material smeltDrop(Material material) {
        return switch (material) {
            case RAW_IRON, IRON_ORE, DEEPSLATE_IRON_ORE -> Material.IRON_INGOT;
            case RAW_GOLD, GOLD_ORE, DEEPSLATE_GOLD_ORE, NETHER_GOLD_ORE -> Material.GOLD_INGOT;
            case RAW_COPPER, COPPER_ORE, DEEPSLATE_COPPER_ORE -> Material.COPPER_INGOT;
            case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            case COBBLESTONE -> Material.STONE;
            case STONE -> Material.SMOOTH_STONE;
            case CLAY -> Material.TERRACOTTA;
            default -> null;
        };
    }

    private boolean isSafeToMine(Block block) {
        Material type = block.getType();
        return !type.isAir() && !block.isLiquid() && type.getHardness() >= 0
                && type != Material.BEDROCK && type != Material.END_PORTAL_FRAME
                && type != Material.END_PORTAL && type != Material.NETHER_PORTAL
                && type != Material.REINFORCED_DEEPSLATE;
    }

    private Material smelted(Material block) {
        return switch (block) {
            case IRON_ORE, DEEPSLATE_IRON_ORE -> Material.IRON_INGOT;
            case GOLD_ORE, DEEPSLATE_GOLD_ORE, NETHER_GOLD_ORE -> Material.GOLD_INGOT;
            case COPPER_ORE, DEEPSLATE_COPPER_ORE -> Material.COPPER_INGOT;
            case ANCIENT_DEBRIS -> Material.NETHERITE_SCRAP;
            case SAND, RED_SAND -> Material.GLASS;
            case COBBLESTONE -> Material.STONE;
            case STONE -> Material.SMOOTH_STONE;
            case CLAY -> Material.TERRACOTTA;
            default -> null;
        };
    }

    @EventHandler(ignoreCancelled = true)
    public void onLumberjack(BlockBreakEvent event) {
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enabled", true)) return;
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants.lumberjack.enabled", true)
                || level(tool, "lumberjack") <= 0 || !tool.getType().name().endsWith("AXE")
                || !isLog(event.getBlock().getType()) || processing.contains(player.getUniqueId())) return;
        event.setCancelled(true);
        processing.add(player.getUniqueId());
        try {
            Queue<Block> queue = new ArrayDeque<>();
            Set<Block> visited = new HashSet<>();
            queue.add(event.getBlock());
            while (!queue.isEmpty() && visited.size() < 128) {
                Block current = queue.poll();
                if (!visited.add(current) || !isLog(current.getType())) continue;
                for (BlockFace face : new BlockFace[]{BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST}) {
                    Block next = current.getRelative(face);
                    if (!visited.contains(next) && isLog(next.getType())) queue.add(next);
                }
                breakWithCustomDrops(current, player, tool);
            }
        } finally { processing.remove(player.getUniqueId()); }
    }

    private boolean isLog(Material material) {
        String name = material.name();
        return name.endsWith("_LOG") || name.endsWith("_WOOD") || name.endsWith("_STEM") || name.endsWith("_HYPHAE");
    }

    private void checkPingers() {
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enabled", true)
                || !plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants.pinger.enabled", true)) return;
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            ItemStack item = player.getInventory().getItemInMainHand();
            if (level(item, "pinger") <= 0 || !(item.getItemMeta() instanceof Damageable damageable)) continue;
            int max = item.getType().getMaxDurability();
            if (max <= 0) continue;
            int remaining = max - damageable.getDamage();
            if (remaining <= max * 0.20 && now - pingerCooldown.getOrDefault(player.getUniqueId(), 0L) >= 5000L) {
                player.sendActionBar(Component.text("§c⚠ Прочность инструмента: " + Math.max(0, remaining) + "/" + max));
                pingerCooldown.put(player.getUniqueId(), now);
            }
        }
    }

    public void stop() {
        if (pingerTask != null) { pingerTask.cancel(); pingerTask = null; }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrops(BlockDropItemEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enabled", true)
                || !plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants.magnet.enabled", true)
                || level(player.getInventory().getItemInMainHand(), "magnet") <= 0) return;
        Iterator<Item> iterator = event.getItems().iterator();
        while (iterator.hasNext()) {
            Item item = iterator.next();
            ItemStack stack = item.getItemStack();
            if (isMagnetValuable(stack.getType())) {
                Location dropLocation = item.getLocation();
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack.clone());
                iterator.remove();
                item.remove();
                for (ItemStack leftover : leftovers.values()) {
                    player.getWorld().dropItemNaturally(dropLocation, leftover);
                }
                continue;
            }
            Vector pull = player.getLocation().add(0, 0.8, 0).toVector().subtract(item.getLocation().toVector());
            if (pull.lengthSquared() > 0.01) item.setVelocity(pull.normalize().multiply(0.45));
        }
    }

    private void giveOrDrop(Player player, org.bukkit.Location location, ItemStack stack) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack.clone());
        for (ItemStack leftover : leftovers.values()) {
            player.getWorld().dropItemNaturally(location, leftover);
        }
    }

    private boolean isMagnetValuable(Material material) {
        return switch (material) {
            case COAL, CHARCOAL, RAW_IRON, RAW_GOLD, RAW_COPPER,
                    IRON_INGOT, GOLD_INGOT, COPPER_INGOT,
                    DIAMOND, EMERALD, LAPIS_LAZULI, REDSTONE,
                    QUARTZ, AMETHYST_SHARD, NETHERITE_SCRAP, NETHERITE_INGOT,
                    ANCIENT_DEBRIS, DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE,
                    EMERALD_ORE, DEEPSLATE_EMERALD_ORE,
                    LAPIS_ORE, DEEPSLATE_LAPIS_ORE,
                    REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE,
                    COAL_ORE, DEEPSLATE_COAL_ORE,
                    IRON_ORE, DEEPSLATE_IRON_ORE,
                    GOLD_ORE, DEEPSLATE_GOLD_ORE, NETHER_GOLD_ORE,
                    COPPER_ORE, DEEPSLATE_COPPER_ORE,
                    NETHER_QUARTZ_ORE,
                    DIAMOND_BLOCK, EMERALD_BLOCK, LAPIS_BLOCK, REDSTONE_BLOCK,
                    COAL_BLOCK, IRON_BLOCK, GOLD_BLOCK, COPPER_BLOCK, NETHERITE_BLOCK -> true;
            default -> false;
        };
    }
}
