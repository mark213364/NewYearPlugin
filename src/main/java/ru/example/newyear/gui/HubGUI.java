package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.GuiStyle;
import ru.example.newyear.NewYearPassManager;
import ru.example.newyear.util.TextUtil;

import java.util.*;

public class HubGUI {
    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<Inventory, String> views = new WeakHashMap<>();
    private final Map<UUID, BukkitTask> animations = new HashMap<>();
    private final Map<Inventory, Integer> passPages = new WeakHashMap<>();

    public HubGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    private ItemStack item(Material material, String name, String... lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        stack.setItemMeta(meta);
        return stack;
    }

    private void register(Inventory inv, String view) {
        inventories.add(inv);
        views.put(inv, view);
    }

    public void openMain(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, TextUtil.gradient("✦ Зимний хаб ✦"));
        register(inv, "main");
        GuiStyle.fill(inv);
        Material[] panes = {Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.WHITE_STAINED_GLASS_PANE};
        for (int i = 0; i < 54; i++) {
            if (i < 9 || i > 44 || i % 9 == 0 || i % 9 == 8) inv.setItem(i, item(panes[0], "§b✦"));
        }
        inv.setItem(4, item(Material.NETHER_STAR, TextUtil.gradient("✦ Новогодний сезон"),
                "§7Выберите нужный раздел ниже", "§8Все возможности сервера в одном месте"));
        inv.setItem(10, item(Material.ENCHANTED_BOOK, TextUtil.gradient("✧ Артефакты"),
                "§7Сферы и талисманы", "§eТолько просмотр — забрать предметы нельзя"));
        inv.setItem(12, item(Material.WRITABLE_BOOK, TextUtil.gradient("✧ Достижения"), "§7Ваш прогресс и награды"));
        inv.setItem(14, item(Material.GOLDEN_HELMET, TextUtil.gradient("✧ Престиж и титулы"), "§7Ваш ранг и путь развития"));
        inv.setItem(16, item(Material.NETHER_STAR, TextUtil.gradient("✧ Глобальные рекорды"), "§7Лучшие игроки сервера"));
        inv.setItem(19, item(Material.WRITABLE_BOOK, TextUtil.gradient("✧ Новогодний пропуск"), "§730 уровней наград", "§eНажмите, чтобы открыть"));
        inv.setItem(21, item(Material.SNOWBALL, TextUtil.gradient("✧ События"), "§7Снежный бой, охота за сокровищами", "§7и битва с Гринчем"));
        inv.setItem(23, item(Material.GOLD_BLOCK, TextUtil.gradient("✧ Золотая рулетка"), "§7Используйте золотой подарок Гринча"));
        inv.setItem(25, item(Material.CHEST, TextUtil.gradient("✧ Мешок Санты"), "§7Открыть обмен обычных подарков"));
        inv.setItem(49, item(Material.BARRIER, "§cЗакрыть"));
        player.openInventory(inv);
        animate(player, inv);
    }

    private void animate(Player player, Inventory inv) {
        stopAnimation(player);
        final int[] frame = {0};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory() != inv) {
                stopAnimation(player);
                return;
            }
            frame[0]++;
            Material pane = frame[0] % 2 == 0 ? Material.LIGHT_BLUE_STAINED_GLASS_PANE : Material.WHITE_STAINED_GLASS_PANE;
            for (int slot : new int[]{0, 8, 45, 53, 4}) {
                inv.setItem(slot, item(pane, frame[0] % 2 == 0 ? "§b✦" : "§f✧"));
            }
        }, 10L, 10L);
        animations.put(player.getUniqueId(), task);
    }

    public void stopAnimation(Player player) {
        BukkitTask task = animations.remove(player.getUniqueId());
        if (task != null) task.cancel();
    }

    public void openAchievements(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, "§0✧ Достижения");
        register(inv, "achievements");
        GuiStyle.fill(inv);
        int slot = 10;
        for (String id : plugin.getProgressManager().getVisibleAchievementIds(player.getUniqueId())) {
            boolean done = plugin.getProgressManager().hasAchievement(player.getUniqueId(), id);
            inv.setItem(slot, item(done ? Material.ENCHANTED_BOOK : Material.BOOK,
                    (done ? "§a✔ " : "§7○ ") + plugin.getProgressManager().getAchievementName(id),
                    done ? "§aВыполнено" : "§7Пока не получено"));
            slot++;
            if (slot % 9 == 8) slot += 2;
        }
        inv.setItem(49, item(Material.ARROW, "§eНазад"));
        player.openInventory(inv);
    }

    public void openPrestige(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, "§0✧ Выбор титула");
        register(inv, "prestige");
        GuiStyle.fill(inv);
        var progress = plugin.getProgressManager();
        int prestige = progress.getPrestige(player.getUniqueId());
        inv.setItem(4, item(Material.GOLDEN_HELMET, "§6Престиж: §e" + prestige,
                "§7Титул выбирается вручную.",
                "§7Закрытые титулы нельзя экипировать."));
        int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24};
        for (int i = 0; i < progress.getTitleIds().size() && i < slots.length; i++) {
            String id = progress.getTitleIds().get(i);
            boolean unlocked = progress.isTitleUnlocked(player.getUniqueId(), id);
            boolean equipped = progress.getEquippedTitle(player.getUniqueId())
                    .equals(progress.getTitleDisplayName(id));
            inv.setItem(slots[i], item(unlocked ? (equipped ? Material.NETHER_STAR : Material.NAME_TAG) : Material.BARRIER,
                    (unlocked ? "§a" : "§c") + progress.getTitleDisplayName(id) + (equipped ? " §e(надет)" : ""),
                    unlocked ? "§aОткрыт" : "§cЗакрыт",
                    "§7Получение: §f" + progress.getTitleRequirement(id),
                    unlocked ? "§eНажмите, чтобы экипировать" : "§8Сначала выполните условие"));
        }
        inv.setItem(49, item(Material.ARROW, "§eНазад"));
        player.openInventory(inv);
    }

    public void openPass(Player player) { openPass(player, 0); }

    private void openPass(Player player, int requestedPage) {
        Inventory inv = Bukkit.createInventory(null, 54, "§0✧ Новогодний пропуск");
        register(inv, "pass");
        GuiStyle.fill(inv);
        var pass = plugin.getNewYearPassManager();
        int maxPage = (NewYearPassManager.MAX_LEVEL - 1) / 21;
        int page = Math.max(0, Math.min(requestedPage, maxPage));
        passPages.put(inv, page);
        int level = pass.getLevel(player.getUniqueId());
        int progress = pass.getProgressXp(player.getUniqueId());
        int next = level >= NewYearPassManager.MAX_LEVEL ? 0 : pass.xpForNextLevel(level);
        inv.setItem(4, item(Material.NETHER_STAR, "§6Уровень пропуска: §e" + level + "/" + NewYearPassManager.MAX_LEVEL,
                "§7Опыт: §b" + progress + "§7/§b" + next,
                "§7Бесплатная ветка доступна всем.",
                "§dПремиум-ветка: " + (pass.isPremium(player.getUniqueId()) ? "§aоткрыта" : "§cзакрыта")));
        int[] levelSlots = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34};
        for (int i = 0; i < levelSlots.length; i++) {
            int tier = page * 21 + i + 1;
            if (tier > NewYearPassManager.MAX_LEVEL) break;
            boolean reached = level >= tier;
            boolean freeClaimed = pass.isClaimed(player.getUniqueId(), tier, false);
            boolean premiumClaimed = pass.isClaimed(player.getUniqueId(), tier, true);
            Material icon = freeClaimed && (!pass.isPremium(player.getUniqueId()) || premiumClaimed)
                    ? Material.NETHER_STAR : reached ? Material.EMERALD_BLOCK : Material.GRAY_STAINED_GLASS_PANE;
            inv.setItem(levelSlots[i], item(icon, (reached ? "§a" : "§7") + "Уровень " + tier,
                    "§aБесплатно: " + (freeClaimed ? "получено" : pass.rewardName(tier, false)),
                    "§dПремиум: " + (premiumClaimed ? "получено" : pass.rewardName(tier, true)),
                    reached ? "§eЛКМ — забрать бесплатно" : "§cУровень ещё закрыт",
                    pass.isPremium(player.getUniqueId()) ? "§eПКМ — забрать премиум" : "§8Премиум закрыт"));
        }
        inv.setItem(45, item(Material.ARROW, "§eПредыдущая страница"));
        inv.setItem(47, item(Material.EMERALD, "§aЗабрать все бесплатные награды"));
        inv.setItem(48, item(Material.DIAMOND, "§dЗабрать все премиум-награды",
                pass.isPremium(player.getUniqueId()) ? "§7Забрать доступные уровни" : "§cПремиум-ветка не открыта"));
        inv.setItem(49, item(Material.ARROW, "§eНазад"));
        inv.setItem(51, item(Material.PAPER, "§7Страница §f" + (page + 1) + "§7/§f" + (maxPage + 1),
                "§7Уровни " + (page * 21 + 1) + "–" + Math.min(NewYearPassManager.MAX_LEVEL, (page + 1) * 21)));
        inv.setItem(53, item(Material.ARROW, "§eСледующая страница"));
        player.openInventory(inv);
    }

    public void openRecords(Player player) {
        Inventory inv = Bukkit.createInventory(null, 54, "§0✧ Глобальные рекорды");
        register(inv, "records");
        GuiStyle.fill(inv);
        fillTop(inv, "kills", 1, "§cТоп убийств", Material.IRON_SWORD);
        fillTop(inv, "grinch_kills", 3, "§2Топ Гринча", Material.SLIME_BALL);
        fillTop(inv, "treasures", 5, "§bТоп сокровищ", Material.CHEST);
        fillTop(inv, "snow_hits", 7, "§fТоп снежных попаданий", Material.SNOWBALL);
        inv.setItem(49, item(Material.ARROW, "§eНазад"));
        player.openInventory(inv);
    }

    private void fillTop(Inventory inv, String stat, int start, String title, Material icon) {
        List<Map.Entry<String, Integer>> top = plugin.getProgressManager().top(stat, 5);
        inv.setItem(start, item(icon, title, "§7Глобальный рейтинг"));
        for (int i = 0; i < top.size(); i++) {
            var row = top.get(i);
            String name;
            try { name = plugin.getProgressManager().getName(UUID.fromString(row.getKey())); }
            catch (IllegalArgumentException ex) { name = row.getKey(); }
            inv.setItem(start + 9 * (i + 1), item(Material.PAPER,
                    "§e" + (i + 1) + ". §f" + name, "§7Результат: §b" + row.getValue()));
        }
    }

    public void openEvents(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, "§0✧ Новогодние события");
        register(inv, "events");
        GuiStyle.fill(inv);
        inv.setItem(11, item(Material.SNOWBALL, "§bСнежный бой", "§7/ny snow join"));
        inv.setItem(13, item(Material.CHEST, "§eОхота за сокровищами", "§7Общий праздничный сундук"));
        inv.setItem(15, item(Material.SLIME_BALL, "§2Битва с Гринчем", "§7Следите за глобальным объявлением"));
        inv.setItem(22, item(Material.ARROW, "§eНазад"));
        player.openInventory(inv);
    }

    public void handleClick(Player player, Inventory inv, int slot) {
        handleClick(player, inv, slot, false);
    }

    public void handleClick(Player player, Inventory inv, int slot, boolean rightClick) {
        String view = views.get(inv);
        if (view == null) return;
        if (view.equals("main") && slot == 49) {
            player.closeInventory();
            return;
        }
        if (view.equals("prestige")) {
            if (slot == 49) { openMain(player); return; }
            int[] slots = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23, 24};
            var ids = plugin.getProgressManager().getTitleIds();
            for (int i = 0; i < slots.length && i < ids.size(); i++) {
                if (slots[i] != slot) continue;
                String id = ids.get(i);
                if (plugin.getProgressManager().equipTitle(player, id)) {
                    player.sendMessage("§aВы экипировали титул: §f" + plugin.getProgressManager().getTitleDisplayName(id));
                } else {
                    player.sendMessage("§cЭтот титул закрыт. §7Получение: " + plugin.getProgressManager().getTitleRequirement(id));
                }
                openPrestige(player);
                return;
            }
            return;
        }
        if (view.equals("pass")) {
            if (slot == 49) { openMain(player); return; }
            var pass = plugin.getNewYearPassManager();
            int page = passPages.getOrDefault(inv, 0);
            if (slot == 45) { openPass(player, page - 1); return; }
            if (slot == 53) { openPass(player, page + 1); return; }
            int[] levelSlots = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34};
            for (int i = 0; i < levelSlots.length; i++) {
                if (levelSlots[i] != slot) continue;
                int tier = page * 21 + i + 1;
                boolean claimed = pass.claim(player, tier, rightClick);
                if (claimed) player.sendMessage("§aНаграда за уровень " + tier + " получена.");
                else player.sendMessage(rightClick && !pass.isPremium(player.getUniqueId())
                        ? "§cПремиум-ветка пропуска закрыта." : "§cНаграда недоступна или уже получена.");
                openPass(player);
                return;
            }
            if (slot == 47 || slot == 48) {
                boolean premium = slot == 48;
                int claimed = 0;
                for (int i = 1; i <= pass.getLevel(player.getUniqueId()) && i <= NewYearPassManager.MAX_LEVEL; i++) {
                    if (pass.claim(player, i, premium)) claimed++;
                }
                if (claimed == 0) player.sendMessage("§cНет доступных наград в этой ветке.");
                else player.sendMessage("§aПолучено наград: " + claimed);
                openPass(player);
            }
            return;
        }
        if (slot == 49 || (view.equals("events") && slot == 22)) {
            openMain(player);
            return;
        }
        if (!view.equals("main")) return;
        switch (slot) {
            case 10 -> plugin.getArtifactGUI().openCategories(player);
            case 12 -> openAchievements(player);
            case 14 -> openPrestige(player);
            case 16 -> openRecords(player);
            case 19 -> openPass(player);
            case 21 -> openEvents(player);
            case 23 -> plugin.getGoldenRouletteGUI().open(player);
            case 25 -> plugin.getExchangeGUI().open(player);
            case 49 -> player.closeInventory();
            default -> { }
        }
    }
}