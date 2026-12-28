package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

public final class AuctionManager implements Listener {
    private static final String TITLE = "§b❄ Новогодний аукцион";
    private static final List<String> CATEGORIES = List.of("Все", "Блоки", "Руды", "Инструменты", "Оружие и броня", "Еда", "Зелья", "Разное");
    private static final int[] ITEM_SLOTS = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43};
    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<UUID, View> views = new HashMap<>();

    public AuctionManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "auction.yml");
        data = YamlConfiguration.loadConfiguration(file);
    }

    public boolean sell(Player player, long price) {
        if (price <= 0 || price > 1_000_000_000_000L) return false;
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand.getType().isAir()) return false;
        int limit = Math.max(1, plugin.getConfigManager().getSettings().getInt("auction.max-listings-per-player", 10));
        if (getPlayerListings(player.getUniqueId()).size() >= limit) return false;
        String id = UUID.randomUUID().toString();
        data.set("listings." + id + ".owner", player.getUniqueId().toString());
        data.set("listings." + id + ".owner-name", player.getName());
        data.set("listings." + id + ".price", price);
        data.set("listings." + id + ".created", System.currentTimeMillis());
        data.set("listings." + id + ".item", hand.clone());
        player.getInventory().setItemInMainHand(null);
        if (!save()) { data.set("listings." + id, null); player.getInventory().setItemInMainHand(hand); player.sendMessage("§cНе удалось сохранить лот. Предмет возвращён."); return false; }
        player.sendMessage("§aПредмет выставлен на аукцион за §b" + format(price) + " ❄");
        return true;
    }

    public void open(Player player, int page, String category) { open(player, page, category, ""); }
    public void openSearch(Player player, int page, String query) { open(player, page, "Все", query); }
    private void open(Player player, int page, String category, String query) {
        page = Math.max(0, page);
        query = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        Inventory inv = Bukkit.createInventory(null, 54, TITLE);
        View view = new View(page, category, false, query);
        views.put(player.getUniqueId(), view);
        fillFrame(inv);
        List<String> ids = filtered(category, query);
        int start = page * ITEM_SLOTS.length;
        for (int i = 0; i < ITEM_SLOTS.length && start + i < ids.size(); i++) {
            String id = ids.get(start + i);
            ItemStack item = data.getItemStack("listings." + id + ".item");
            if (item == null || item.getType().isAir()) continue;
            ItemStack display = item.clone();
            ItemMeta meta = display.getItemMeta();
            List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("§7Продавец: §f" + data.getString("listings." + id + ".owner-name", "Неизвестно"));
            lore.add("§7Цена: §b" + format(data.getLong("listings." + id + ".price")) + " ❄");
            lore.add("§eНажмите, чтобы купить");
            meta.setLore(lore);
            display.setItemMeta(meta);
            inv.setItem(ITEM_SLOTS[i], display);
        }
        int pages = Math.max(1, (ids.size() + ITEM_SLOTS.length - 1) / ITEM_SLOTS.length);
        inv.setItem(45, button(Material.SPECTRAL_ARROW, "§eПредыдущая страница", "§7" + (page > 0 ? "Перейти назад" : "Вы уже на первой странице")));
        inv.setItem(47, button(Material.PAPER, "§fСтраница §e" + (page + 1) + "§7/§e" + pages, "§7Лотов найдено: §f" + ids.size()));
        inv.setItem(48, button(Material.COMPASS, "§bКатегория: §f" + category,
                "§eЛКМ — следующая категория", "§eПКМ — предыдущая категория"));
        inv.setItem(49, button(Material.ENDER_PEARL, "§aОбновить", "§7Обновить текущую страницу"));
        inv.setItem(50, button(Material.CHEST, "§bМои лоты", "§7Предметы, выставленные вами"));
        inv.setItem(53, button(Material.SPECTRAL_ARROW, "§eСледующая страница", "§7Перейти вперёд"));
        player.openInventory(inv);
    }

    public void openMine(Player player, int page) {
        Inventory inv = Bukkit.createInventory(null, 54, "§b❄ Мои лоты");
        views.put(player.getUniqueId(), new View(Math.max(0, page), "Все", true, ""));
        fillFrame(inv);
        List<String> ids = getPlayerListings(player.getUniqueId());
        int start = Math.max(0, page) * ITEM_SLOTS.length;
        for (int i = 0; i < ITEM_SLOTS.length && start + i < ids.size(); i++) {
            String id = ids.get(start + i);
            ItemStack item = data.getItemStack("listings." + id + ".item");
            if (item == null) continue;
            ItemStack display = item.clone();
            ItemMeta meta = display.getItemMeta();
            List<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("§7Цена: §b" + format(data.getLong("listings." + id + ".price")) + " ❄");
            lore.add("§cНажмите, чтобы снять с продажи");
            meta.setLore(lore); display.setItemMeta(meta);
            inv.setItem(ITEM_SLOTS[i], display);
        }
        int pages = Math.max(1, (ids.size() + ITEM_SLOTS.length - 1) / ITEM_SLOTS.length);
        inv.setItem(45, button(Material.SPECTRAL_ARROW, "§eПредыдущая страница"));
        inv.setItem(47, button(Material.PAPER, "§fСтраница §e" + (page + 1) + "§7/§e" + pages, "§7Ваших лотов: §f" + ids.size()));
        inv.setItem(49, button(Material.ENDER_PEARL, "§aОбновить", "§7Обновить мои лоты"));
        inv.setItem(50, button(Material.CHEST, "§bК аукциону", "§7Вернуться"));
        inv.setItem(53, button(Material.SPECTRAL_ARROW, "§eСледующая страница"));
        player.openInventory(inv);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        String title = event.getView().getTitle();
        if (title.equals(TITLE) || title.equals("§b❄ Мои лоты")) event.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        View view = views.get(player.getUniqueId());
        if (view == null) return;
        String title = event.getView().getTitle();
        if (!title.equals(TITLE) && !title.equals("§b❄ Мои лоты")) return;
        event.setCancelled(true);
        if (event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        if (slot == 45) {
            if (view.page <= 0) return;
            if (view.mine) openMine(player, view.page - 1);
            else open(player, view.page - 1, view.category, view.search);
            return;
        }
        if (slot == 53) {
            int count = view.mine ? getPlayerListings(player.getUniqueId()).size() : filtered(view.category, view.search).size();
            int lastPage = Math.max(0, (count - 1) / ITEM_SLOTS.length);
            if (view.page >= lastPage) return;
            if (view.mine) openMine(player, view.page + 1);
            else open(player, view.page + 1, view.category, view.search);
            return;
        }
        if (view.mine) {
            if (slot == 49) { open(player, 0, "Все"); return; }
            int index = indexOfSlot(slot);
            List<String> ids = getPlayerListings(player.getUniqueId());
            int at = view.page * ITEM_SLOTS.length + index;
            if (index >= 0 && at < ids.size()) {
                String id = ids.get(at);
                ItemStack item = data.getItemStack("listings." + id + ".item");
                long oldPrice = data.getLong("listings." + id + ".price");
                long oldCreated = data.getLong("listings." + id + ".created");
                data.set("listings." + id, null);
                if (!save()) { data.set("listings." + id + ".owner", player.getUniqueId().toString()); data.set("listings." + id + ".owner-name", player.getName()); data.set("listings." + id + ".price", oldPrice); data.set("listings." + id + ".created", oldCreated); data.set("listings." + id + ".item", item); player.sendMessage("§cНе удалось сохранить снятие лота."); return; }
                if (item != null) give(player, item);
                openMine(player, view.page);
            }
            return;
        }
        if (slot == 49) { if (view.mine) openMine(player, view.page); else open(player, view.page, view.category, view.search); return; }
        if (slot == 50) { if (view.mine) open(player, 0, "Все"); else openMine(player, 0); return; }
        if (slot == 48) {
            int current = CATEGORIES.indexOf(view.category);
            if (current < 0) current = 0;
            int direction = event.getClick() == ClickType.RIGHT ? -1 : 1;
            int next = (current + direction + CATEGORIES.size()) % CATEGORIES.size();
            open(player, 0, CATEGORIES.get(next), view.search);
            return;
        }
        int index = indexOfSlot(slot);
        List<String> ids = filtered(view.category, view.search);
        int at = view.page * ITEM_SLOTS.length + index;
        if (index < 0 || at >= ids.size()) return;
        String id = ids.get(at);
        String path = "listings." + id;
        UUID owner;
        try { owner = UUID.fromString(data.getString(path + ".owner", "")); }
        catch (IllegalArgumentException ex) { return; }
        if (owner.equals(player.getUniqueId())) { player.sendMessage("§cНельзя купить собственный лот. Откройте «Мои лоты», чтобы снять его."); return; }
        long price = data.getLong(path + ".price");
        ItemStack item = data.getItemStack(path + ".item");
        String ownerName = data.getString(path + ".owner-name", "игрок");
        long created = data.getLong(path + ".created");
        if (item == null || item.getType().isAir() || price <= 0) { player.sendMessage("§cЛот повреждён или недействителен."); return; }
        data.set(path, null);
        if (!save()) {
            data.set(path + ".owner", owner.toString()); data.set(path + ".owner-name", ownerName);
            data.set(path + ".price", price); data.set(path + ".created", created); data.set(path + ".item", item);
            player.sendMessage("§cПокупка отменена: не удалось сохранить аукцион."); return;
        }
        if (!plugin.getSnowCoinManager().transferBetween(player.getUniqueId(), owner, price, "покупка лота на аукционе")) {
            data.set(path + ".owner", owner.toString()); data.set(path + ".owner-name", ownerName);
            data.set(path + ".price", price); data.set(path + ".created", created); data.set(path + ".item", item);
            if (!save()) plugin.getLogger().severe("КРИТИЧНО: не удалось восстановить лот " + id + " после неудачной оплаты.");
            player.sendMessage("§cПокупка отменена: не удалось провести оплату."); return;
        }
        give(player, item);
        Player seller = Bukkit.getPlayer(owner);
        if (seller != null) seller.sendMessage("§aВаш лот куплен игроком §e" + player.getName() + "§a за §b" + format(price) + " ❄");
        player.sendMessage("§aВы купили предмет у §e" + ownerName + "§a за §b" + format(price) + " ❄");
        open(player, view.page, view.category, view.search);
    }

    public void forget(Player player) { views.remove(player.getUniqueId()); }

    private List<String> filtered(String category, String query) {
        ConfigurationSection section = data.getConfigurationSection("listings");
        if (section == null) return List.of();
        List<String> ids = new ArrayList<>(section.getKeys(false));
        ids.removeIf(id -> {
            ItemStack item = data.getItemStack("listings." + id + ".item");
            return item == null || (!category.equals("Все") && !categoryOf(item.getType()).equals(category)) || (!query.isBlank() && !matchesSearch(item.getType(), query));
        });
        ids.sort(Comparator.comparingLong(id -> data.getLong("listings." + id + ".created", 0L)).reversed());
        return ids;
    }

    private List<String> getPlayerListings(UUID uuid) {
        ConfigurationSection section = data.getConfigurationSection("listings");
        if (section == null) return List.of();
        return section.getKeys(false).stream().filter(id -> uuid.toString().equals(data.getString("listings." + id + ".owner"))).toList();
    }

    private String categoryOf(Material material) {
        String n = material.name();
        if (n.contains("ORE") || n.contains("INGOT") || n.contains("GEM") || n.contains("RAW_")) return "Руды";
        if (material.isBlock()) return "Блоки";
        if (n.contains("SWORD") || n.contains("BOW") || n.contains("CROSSBOW") || n.contains("ARMOR") || n.contains("HELMET") || n.contains("CHESTPLATE") || n.contains("LEGGINGS") || n.contains("BOOTS") || n.contains("SHIELD")) return "Оружие и броня";
        if (n.contains("PICKAXE") || n.contains("AXE") || n.contains("SHOVEL") || n.contains("HOE") || n.contains("SHEARS") || n.contains("FISHING_ROD")) return "Инструменты";
        if (n.contains("POTION") || n.contains("TIPPED_ARROW")) return "Зелья";
        if (n.contains("APPLE") || n.contains("BREAD") || n.contains("COOKED_") || n.contains("MEAT") || n.contains("CARROT") || n.contains("POTATO") || n.contains("COOKIE") || n.contains("PIE")) return "Еда";
        return "Разное";
    }

    private boolean matchesSearch(Material material, String query) {
        String q = query.toLowerCase(Locale.ROOT).replace('ё', 'е').trim();
        if (material.name().toLowerCase(Locale.ROOT).contains(q)) return true;
        for (String name : russianNames(material)) {
            String normalized = name.replace('ё', 'е');
            if (normalized.contains(q) || q.contains(normalized)) return true;
        }
        return false;
    }
    private List<String> russianNames(Material m) {
        return switch (m) {
            case DIAMOND -> List.of("алмаз", "алмазы", "алмазный кристалл");
            case DIAMOND_ORE, DEEPSLATE_DIAMOND_ORE -> List.of("алмазная руда", "руда алмазов");
            case DIAMOND_BLOCK -> List.of("алмазный блок", "блок алмазов");
            case IRON_INGOT -> List.of("железо", "железный слиток", "слиток железа");
            case IRON_ORE, DEEPSLATE_IRON_ORE, RAW_IRON, RAW_IRON_BLOCK, IRON_BLOCK -> List.of("железо", "железная руда", "железный блок", "сырая железная руда");
            case GOLD_INGOT -> List.of("золото", "золотой слиток", "слиток золота");
            case GOLD_ORE, DEEPSLATE_GOLD_ORE, RAW_GOLD, RAW_GOLD_BLOCK, GOLD_BLOCK -> List.of("золото", "золотая руда", "золотой блок");
            case EMERALD, EMERALD_ORE, DEEPSLATE_EMERALD_ORE, EMERALD_BLOCK -> List.of("изумруд", "изумруды", "изумрудная руда", "изумрудный блок");
            case COAL, COAL_ORE, DEEPSLATE_COAL_ORE, COAL_BLOCK -> List.of("уголь", "угольная руда", "угольный блок");
            case COPPER_INGOT, COPPER_ORE, DEEPSLATE_COPPER_ORE, RAW_COPPER, RAW_COPPER_BLOCK, COPPER_BLOCK -> List.of("медь", "медный слиток", "медная руда", "медный блок");
            case LAPIS_LAZULI, LAPIS_ORE, DEEPSLATE_LAPIS_ORE, LAPIS_BLOCK -> List.of("лазурит", "лазуритовая руда", "блок лазурита");
            case REDSTONE, REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE, REDSTONE_BLOCK -> List.of("редстоун", "красная пыль", "редстоуновая руда", "блок редстоуна");
            case NETHERITE_INGOT, NETHERITE_SCRAP, ANCIENT_DEBRIS, NETHERITE_BLOCK -> List.of("незерит", "незеритовый слиток", "незеритовый лом", "древние обломки");
            case NETHER_QUARTZ_ORE, QUARTZ, QUARTZ_BLOCK -> List.of("кварц", "кварцевая руда", "кварцевый блок");
            case COBBLESTONE -> List.of("булыжник", "камень"); case STONE -> List.of("камень", "stone");
            case DIRT -> List.of("земля", "дёрн", "грунт"); case SAND -> List.of("песок"); case OBSIDIAN -> List.of("обсидиан");
            case OAK_LOG, OAK_WOOD -> List.of("дуб", "дубовое бревно", "бревно дуба"); case OAK_PLANKS -> List.of("дубовые доски", "доски дуба");
            case SPRUCE_LOG, SPRUCE_WOOD -> List.of("ель", "еловое бревно"); case SPRUCE_PLANKS -> List.of("еловые доски");
            case BREAD -> List.of("хлеб"); case GOLDEN_APPLE -> List.of("золотое яблоко"); case ENCHANTED_GOLDEN_APPLE -> List.of("зачарованное золотое яблоко", "чарка");
            case DIAMOND_SWORD -> List.of("алмазный меч"); case IRON_SWORD -> List.of("железный меч"); case NETHERITE_SWORD -> List.of("незеритовый меч");
            case DIAMOND_PICKAXE -> List.of("алмазная кирка"); case IRON_PICKAXE -> List.of("железная кирка"); case NETHERITE_PICKAXE -> List.of("незеритовая кирка");
            default -> List.of();
        };
    }
    private int indexOfSlot(int slot) {
        for (int i = 0; i < ITEM_SLOTS.length; i++) if (ITEM_SLOTS[i] == slot) return i;
        return -1;
    }

    private void fillFrame(Inventory inv) {
        ItemStack pane = button(Material.LIGHT_BLUE_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 54; i++) if (i < 9 || i > 44 || i % 9 == 0 || i % 9 == 8) inv.setItem(i, pane);
    }

    private ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta(); meta.setDisplayName(name); meta.setLore(Arrays.asList(lore)); item.setItemMeta(meta);
        return item;
    }

    private void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        left.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }

    private String format(long value) { return String.format("%,d", value); }

    private boolean save() {
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            Files.createDirectories(file.getParentFile().toPath());
            data.save(temp);
            try { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить auction.yml: " + ex.getMessage());
            try { Files.deleteIfExists(temp.toPath()); } catch (IOException ignored) { }
            return false;
        }
    }

    private record View(int page, String category, boolean mine, String search) { }
}
