package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;

public class ProgressManager implements Listener {
    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, String> achievements = new LinkedHashMap<>();

    public ProgressManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "progress.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        registerAchievements();
        for (Player player : Bukkit.getOnlinePlayers()) applyTitle(player);
    }

    private void registerAchievements() {
        achievements.put("first_blood", "§cПервая кровь");
        achievements.put("secret_first_boss", "§5Первое столкновение");
        achievements.put("secret_boss_trio", "§dОхотник на легенд");
        achievements.put("secret_night_owl", "§8Полуночник");
        achievements.put("secret_hoarder", "§6Тайный кладовщик");
        achievements.put("secret_archivist", "§5Хранитель коллекции");
        achievements.put("secret_flawless_boss", "§bНесломленный герой");
        achievements.put("slayer_10", "§cОхотник");
        achievements.put("slayer_50", "§4Истребитель");
        achievements.put("treasure_1", "§bИскатель сокровищ");
        achievements.put("treasure_10", "§3Повелитель тайников");
        achievements.put("snow_1", "§fСнежный боец");
        achievements.put("snow_100", "§bМастер снежной битвы");
        achievements.put("grinch_1", "§aСпаситель праздника");
        achievements.put("grinch_5", "§2Кошмар Гринча");
        achievements.put("slayer_100", "§4Легендарный охотник");
        achievements.put("slayer_250", "§cУгроза миров");
        achievements.put("treasure_25", "§bХозяин тайников");
        achievements.put("snow_500", "§fСнежная легенда");
        achievements.put("grinch_10", "§2Заклятый враг Гринча");
        achievements.put("artifact_1", "§dПервый артефакт");
        achievements.put("artifact_5", "§5Коллекционер");
        achievements.put("artifact_10", "§5Хранитель реликвий");
        achievements.put("enchant_1", "§bМастер чар");
        achievements.put("enchant_10", "§3Знаток зачарований");
        achievements.put("enchant_25", "§3Архимаг зачарований");
        achievements.put("slayer_500", "§4Легенда охоты");
        achievements.put("treasure_50", "§bВластелин сокровищ");
        achievements.put("snow_1000", "§fКороль снежной арены");
        achievements.put("grinch_25", "§2Погибель Гринча");
        achievements.put("artifact_13", "§dПолная коллекция");
        achievements.put("enchant_50", "§5Закалённый зачарователь");
        achievements.put("slayer_1000", "§4Тысяча побед");
        achievements.put("treasure_100", "§bЛегенда кладоискателей");
        achievements.put("snow_join_10", "§fПостоянный участник");
        achievements.put("snow_join_50", "§bДуша снежной арены");
        achievements.put("snow_hits_2500", "§fСнежный мастер");
        achievements.put("snow_hits_5000", "§bПовелитель метели");
        achievements.put("grinch_50", "§2Конец зелёной угрозы");
    }

    public void recordTreasureOpen(Player player, String eventId) {
        String marker = "players." + player.getUniqueId() + ".treasure_events." + eventId;
        if (data.getBoolean(marker)) return;
        data.set(marker, true);
        addStat(player, "treasures", 1);
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent event) {
        addStat(event.getEntity(), "deaths", 1);
    }

    public void addStat(Player player, String stat, int amount) {
        if (amount <= 0) return;
        String base = "players." + player.getUniqueId();
        int value = Math.max(0, data.getInt(base + ".stats." + stat, 0) + amount);
        data.set(base + ".name", player.getName());
        data.set(base + ".stats." + stat, value);
        if (plugin.getNewYearPassManager() != null) plugin.getNewYearPassManager().addXp(player, stat.equals("kills") ? amount * 5 : stat.equals("treasures") ? amount * 20 : stat.equals("snow_hits") ? amount * 2 : 0, stat);
        checkAchievements(player, stat, value);
        save();
    }

    public void addStat(UUID uuid, String name, String stat, int amount) {
        if (amount <= 0) return;
        String base = "players." + uuid;
        int value = Math.max(0, data.getInt(base + ".stats." + stat, 0) + amount);
        data.set(base + ".name", name);
        data.set(base + ".stats." + stat, value);
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            if (stat.equals("grinch_kills")) plugin.getNewYearPassManager().addXp(online, amount * 100, "победа над Гринчем");
            checkAchievements(online, stat, value);
        }
        else checkOfflineAchievements(uuid, stat, value);
        save();
    }

    private void checkAchievements(Player player, String stat, int value) {
        String uuid = player.getUniqueId().toString();
        if (stat.equals("kills")) {
            if (value >= 1) unlock(player, "first_blood", 2);
            if (value >= 10) unlock(player, "slayer_10", 5);
            if (value >= 50) unlock(player, "slayer_50", 12);
            if (value >= 100) unlock(player, "slayer_100", 20);
            if (value >= 250) unlock(player, "slayer_250", 40);
            if (value >= 500) unlock(player, "slayer_500", 60);
            if (value >= 1000) unlock(player, "slayer_1000", 100);
        } else if (stat.equals("treasures")) {
            if (value >= 1) unlock(player, "treasure_1", 3);
            if (value >= 10) unlock(player, "treasure_10", 10);
            if (value >= 25) unlock(player, "treasure_25", 25);
            if (value >= 50) unlock(player, "treasure_50", 50);
            if (value >= 100) unlock(player, "treasure_100", 100);
        } else if (stat.equals("artifact_uses")) {
            if (value >= 1) unlock(player, "artifact_1", 3);
            if (value >= 5) unlock(player, "artifact_5", 10);
            if (value >= 10) unlock(player, "artifact_10", 20);
            if (value >= 13) unlock(player, "artifact_13", 40);
        } else if (stat.equals("enchants_applied")) {
            if (value >= 1) unlock(player, "enchant_1", 3);
            if (value >= 10) unlock(player, "enchant_10", 12);
            if (value >= 25) unlock(player, "enchant_25", 25);
            if (value >= 50) unlock(player, "enchant_50", 50);
        } else if (stat.equals("snow_joins")) {
            if (value >= 1) unlock(player, "snow_1", 2);
            if (value >= 10) unlock(player, "snow_join_10", 10);
            if (value >= 50) unlock(player, "snow_join_50", 35);
        } else if (stat.equals("snow_hits")) {
            if (value >= 100) unlock(player, "snow_100", 8);
            if (value >= 500) unlock(player, "snow_500", 20);
            if (value >= 1000) unlock(player, "snow_1000", 40);
            if (value >= 2500) unlock(player, "snow_hits_2500", 75);
            if (value >= 5000) unlock(player, "snow_hits_5000", 150);
        } else if (stat.equals("grinch_kills")) {
            if (value >= 1) unlock(player, "grinch_1", 10);
            if (value >= 5) unlock(player, "grinch_5", 25);
            if (value >= 10) unlock(player, "grinch_10", 50);
            if (value >= 25) unlock(player, "grinch_25", 100);
            if (value >= 50) unlock(player, "grinch_50", 200);
        }
        checkSecretAchievements(player, stat);
        updatePrestige(player);
    }

    private void checkSecretAchievements(Player player, String stat) {
        UUID uuid = player.getUniqueId();
        int krampus = getStat(uuid, "krampus_kills");
        int tree = getStat(uuid, "cursed_tree_kills");
        int golem = getStat(uuid, "snow_golem_kills");
        if (krampus + tree + golem >= 1) unlockSecretAchievement(player, "secret_first_boss", 10);
        long worldTime = player.getWorld().getTime();
        boolean bossKillStat = stat.equals("krampus_kills") || stat.equals("cursed_tree_kills") || stat.equals("snow_golem_kills");
        if (bossKillStat && krampus + tree + golem >= 1 && worldTime >= 13000 && worldTime <= 23000)
            unlockSecretAchievement(player, "secret_night_owl", 20);
        if (krampus >= 1 && tree >= 1 && golem >= 1) unlockSecretAchievement(player, "secret_boss_trio", 35);
        if (getStat(uuid, "treasures") >= 100) unlockSecretAchievement(player, "secret_hoarder", 25);
        if (getStat(uuid, "artifact_uses") >= 13 && getStat(uuid, "enchants_applied") >= 50)
            unlockSecretAchievement(player, "secret_archivist", 30);
    }

    private void checkOfflineAchievements(UUID uuid, String stat, int value) {
        if (stat.equals("kills")) {
            if (value >= 1) unlockOffline(uuid, "first_blood", 2);
            if (value >= 10) unlockOffline(uuid, "slayer_10", 5);
            if (value >= 50) unlockOffline(uuid, "slayer_50", 12);
            if (value >= 100) unlockOffline(uuid, "slayer_100", 20);
            if (value >= 250) unlockOffline(uuid, "slayer_250", 40);
            if (value >= 500) unlockOffline(uuid, "slayer_500", 60);
            if (value >= 1000) unlockOffline(uuid, "slayer_1000", 100);
        }
        if (stat.equals("treasures")) {
            if (value >= 1) unlockOffline(uuid, "treasure_1", 3);
            if (value >= 10) unlockOffline(uuid, "treasure_10", 10);
            if (value >= 25) unlockOffline(uuid, "treasure_25", 25);
            if (value >= 50) unlockOffline(uuid, "treasure_50", 50);
            if (value >= 100) unlockOffline(uuid, "treasure_100", 100);
        }
        if (stat.equals("artifact_uses")) {
            if (value >= 1) unlockOffline(uuid, "artifact_1", 3);
            if (value >= 5) unlockOffline(uuid, "artifact_5", 10);
            if (value >= 10) unlockOffline(uuid, "artifact_10", 20);
            if (value >= 13) unlockOffline(uuid, "artifact_13", 40);
        }
        if (stat.equals("enchants_applied")) {
            if (value >= 1) unlockOffline(uuid, "enchant_1", 3);
            if (value >= 10) unlockOffline(uuid, "enchant_10", 12);
            if (value >= 25) unlockOffline(uuid, "enchant_25", 25);
            if (value >= 50) unlockOffline(uuid, "enchant_50", 50);
        }
        if (stat.equals("snow_joins")) {
            if (value >= 1) unlockOffline(uuid, "snow_1", 2);
            if (value >= 10) unlockOffline(uuid, "snow_join_10", 10);
            if (value >= 50) unlockOffline(uuid, "snow_join_50", 35);
        }
        if (stat.equals("snow_hits")) {
            if (value >= 100) unlockOffline(uuid, "snow_100", 8);
            if (value >= 500) unlockOffline(uuid, "snow_500", 20);
            if (value >= 1000) unlockOffline(uuid, "snow_1000", 40);
            if (value >= 2500) unlockOffline(uuid, "snow_hits_2500", 75);
            if (value >= 5000) unlockOffline(uuid, "snow_hits_5000", 150);
        }
        if (stat.equals("grinch_kills")) {
            if (value >= 1) unlockOffline(uuid, "grinch_1", 10);
            if (value >= 5) unlockOffline(uuid, "grinch_5", 25);
            if (value >= 10) unlockOffline(uuid, "grinch_10", 50);
            if (value >= 25) unlockOffline(uuid, "grinch_25", 100);
            if (value >= 50) unlockOffline(uuid, "grinch_50", 200);
        }
        updateOfflinePrestige(uuid);
    }

    private void unlockOffline(UUID uuid, String id, int emeralds) {
        emeralds = Math.max(0, plugin.getConfigManager().getSettings().getInt("progress.achievement-rewards." + id, emeralds));
        String path = "players." + uuid + ".achievements." + id;
        if (data.getBoolean(path)) return;
        data.set(path, true);
        addPendingReward(uuid, getName(uuid), emeralds, 0, 0, false);
    }

    private void unlock(Player player, String id, int emeralds) {
        emeralds = Math.max(0, plugin.getConfigManager().getSettings().getInt("progress.achievement-rewards." + id, emeralds));
        String path = "players." + player.getUniqueId() + ".achievements." + id;
        if (data.getBoolean(path)) return;
        data.set(path, true);
        player.sendMessage("§6✦ §aДостижение получено: " + achievements.getOrDefault(id, id));
        player.sendMessage("§7Награда: §a" + emeralds + " изумрудов");
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(new ItemStack(Material.EMERALD, emeralds));
        leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        save();
    }

    private int calculatePrestige(UUID uuid) {
        int kills = getStat(uuid, "kills");
        int boss = getStat(uuid, "grinch_kills");
        int treasures = getStat(uuid, "treasures");
        int snowHits = getStat(uuid, "snow_hits");
        int artifacts = getStat(uuid, "artifact_uses");
        int enchants = getStat(uuid, "enchants_applied");
        if (boss >= 25 && kills >= 1000 && treasures >= 100 && snowHits >= 2500) return 6;
        if (boss >= 10 && snowHits >= 1000 && artifacts >= 13 && enchants >= 50) return 5;
        if (boss >= 10 && kills >= 500 && treasures >= 50) return 4;
        if (boss >= 5) return 3;
        if (boss >= 1) return 2;
        if (kills >= 50) return 1;
        return 0;
    }

    private void updatePrestige(Player player) {
        UUID uuid = player.getUniqueId();
        int prestige = calculatePrestige(uuid);
        String path = "players." + uuid + ".prestige";
        if (prestige > data.getInt(path, 0)) {
            data.set(path, prestige);
            player.sendMessage("§6✦ §eВаш престиж повышен до " + prestige + " — " + getTitle(uuid) + "!");
            applyTitle(player);
            save();
        }
    }

    private void updateOfflinePrestige(UUID uuid) {
        String path = "players." + uuid + ".prestige";
        int prestige = calculatePrestige(uuid);
        if (prestige > data.getInt(path, 0)) {
            data.set(path, prestige);
            save();
        }
    }

    public void applyTitle(Player player) {
        updatePrestige(player);
        UUID uuid = player.getUniqueId();
        String id = data.getString("players." + uuid + ".equipped_title", "");
        String prefix = isTitleUnlocked(uuid, id) ? getTitlePrefix(id) : "";
        player.setPlayerListName(prefix + player.getName());
        player.setDisplayName(prefix + player.getName());
    }

    private String getTitlePrefix(String id) {
        String name = getTitleDisplayName(id);
        String color = switch (id) {
            case "veteran", "snow_fighter" -> "§b";
            case "snow_golem_slayer" -> "§f";
            case "grinch_hunter", "tree_savior" -> "§2";
            case "frost_lord", "snow_king" -> "§3";
            case "holiday_absolute", "secret_keeper" -> "§d";
            case "treasure_seeker" -> "§6";
            case "krampus_slayer" -> "§c";
            default -> "§7";
        };
        return color + "[" + name + "] §r";
    }

    public List<String> getTitleIds() {
        return List.of("veteran", "grinch_hunter", "winter_legend", "winter_master", "frost_lord",
                "holiday_absolute", "treasure_seeker", "snow_fighter", "snow_king",
                "secret_keeper", "krampus_slayer", "tree_savior", "snow_golem_slayer");
    }

    public String getTitleDisplayName(String id) {
        return switch (id) {
            case "veteran" -> "Ветеран";
            case "grinch_hunter" -> "Гроза Гринча";
            case "winter_legend" -> "Легенда зимы";
            case "winter_master" -> "Повелитель зимы";
            case "frost_lord" -> "Ледяной властелин";
            case "holiday_absolute" -> "Абсолют праздника";
            case "treasure_seeker" -> "Искатель сокровищ";
            case "snow_fighter" -> "Снежный боец";
            case "snow_king" -> "Король снежной арены";
            case "secret_keeper" -> "Хранитель тайн";
            case "krampus_slayer" -> "Победитель Крампуса";
            case "tree_savior" -> "Спаситель ёлки";
            case "snow_golem_slayer" -> "Покоритель снегов";
            default -> "Неизвестный титул";
        };
    }

    public String getTitleRequirement(String id) {
        return switch (id) {
            case "veteran" -> "Совершить 50 убийств";
            case "grinch_hunter" -> "Победить Гринча хотя бы 1 раз";
            case "winter_legend" -> "Получить престиж 3";
            case "winter_master" -> "Получить престиж 4";
            case "frost_lord" -> "Получить престиж 5";
            case "holiday_absolute" -> "Получить престиж 6";
            case "treasure_seeker" -> "Открыть 10 праздничных сундуков";
            case "snow_fighter" -> "Набрать 100 попаданий в снежном бою";
            case "snow_king" -> "Набрать 1000 попаданий в снежном бою";
            case "secret_keeper" -> "Открыть 5 секретных достижений";
            case "krampus_slayer" -> "Победить Крампуса";
            case "tree_savior" -> "Победить Проклятую ёлку";
            case "snow_golem_slayer" -> "Победить Снежного голема";
            default -> "Условие не задано";
        };
    }

    public boolean isTitleUnlocked(UUID uuid, String id) {
        if (id == null || id.isBlank()) return false;
        return switch (id) {
            case "veteran" -> getStat(uuid, "kills") >= 50;
            case "grinch_hunter" -> getStat(uuid, "grinch_kills") >= 1;
            case "winter_legend" -> getPrestige(uuid) >= 3;
            case "winter_master" -> getPrestige(uuid) >= 4;
            case "frost_lord" -> getPrestige(uuid) >= 5;
            case "holiday_absolute" -> getPrestige(uuid) >= 6;
            case "treasure_seeker" -> getStat(uuid, "treasures") >= 10;
            case "snow_fighter" -> getStat(uuid, "snow_hits") >= 100;
            case "snow_king" -> getStat(uuid, "snow_hits") >= 1000;
            case "secret_keeper" -> getUnlockedSecretAchievementCount(uuid) >= 5;
            case "krampus_slayer" -> getStat(uuid, "krampus_kills") >= 1;
            case "tree_savior" -> getStat(uuid, "cursed_tree_kills") >= 1;
            case "snow_golem_slayer" -> getStat(uuid, "snow_golem_kills") >= 1;
            default -> false;
        };
    }

    public int getUnlockedSecretAchievementCount(UUID uuid) {
        int count = 0;
        for (String id : List.of("secret_first_boss", "secret_boss_trio", "secret_night_owl",
                "secret_hoarder", "secret_archivist")) {
            if (hasAchievement(uuid, id)) count++;
        }
        return count;
    }

    public boolean equipTitle(Player player, String id) {
        UUID uuid = player.getUniqueId();
        if (!isTitleUnlocked(uuid, id)) return false;
        data.set("players." + uuid + ".equipped_title", id);
        applyTitle(player);
        save();
        return true;
    }

    public String getEquippedTitle(UUID uuid) {
        String id = data.getString("players." + uuid + ".equipped_title", "");
        return isTitleUnlocked(uuid, id) ? getTitleDisplayName(id) : "";
    }

    public int getStat(UUID uuid, String stat) {
        return data.getInt("players." + uuid + ".stats." + stat, 0);
    }

    public boolean hasAchievement(UUID uuid, String id) {
        return data.getBoolean("players." + uuid + ".achievements." + id, false);
    }

    public String getName(UUID uuid) {
        return data.getString("players." + uuid + ".name", uuid.toString().substring(0, 8));
    }

    public int getPrestige(UUID uuid) {
        return data.getInt("players." + uuid + ".prestige", 0);
    }

    public String getTitle(UUID uuid) {
        return getEquippedTitle(uuid);
    }

    public List<String> getAchievementIds() {
        return new ArrayList<>(achievements.keySet());
    }

    public List<String> getVisibleAchievementIds(UUID uuid) {
        List<String> visible = new ArrayList<>();
        for (String id : achievements.keySet()) {
            if (!id.startsWith("secret_") || hasAchievement(uuid, id)) visible.add(id);
        }
        return visible;
    }

    public void unlockSecretAchievement(Player player, String id, int emeralds) {
        if (id == null || !id.startsWith("secret_") || !achievements.containsKey(id)) return;
        unlock(player, id, emeralds);
    }

    public String getAchievementName(String id) {
        return achievements.getOrDefault(id, id);
    }

    public List<Map.Entry<String, Integer>> top(String stat, int limit) {
        List<Map.Entry<String, Integer>> rows = new ArrayList<>();
        var section = data.getConfigurationSection("players");
        if (section == null) return rows;
        for (String uuid : section.getKeys(false)) {
            rows.add(Map.entry(uuid, data.getInt("players." + uuid + ".stats." + stat, 0)));
        }
        rows.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        return rows.stream().limit(limit).toList();
    }


    public void recordArtifactUse(Player player, String artifactId) {
        String marker = "players." + player.getUniqueId() + ".used_artifacts." + artifactId;
        if (data.getBoolean(marker)) return;
        data.set(marker, true);
        addStat(player, "artifact_uses", 1);
    }

    public void addPendingReward(UUID uuid, String name, int emeralds, int experienceBottles,
                                 int diamonds, boolean goldenGift) {
        String base = "players." + uuid + ".pending.";
        data.set("players." + uuid + ".name", name);
        data.set(base + "emeralds", data.getInt(base + "emeralds", 0) + emeralds);
        data.set(base + "experience", data.getInt(base + "experience", 0) + experienceBottles);
        data.set(base + "diamonds", data.getInt(base + "diamonds", 0) + diamonds);
        if (goldenGift) data.set(base + "golden_gifts", data.getInt(base + "golden_gifts", 0) + 1);
        save();
    }

    public void claimPending(Player player) {
        String base = "players." + player.getUniqueId() + ".pending.";
        int emeralds = data.getInt(base + "emeralds", 0);
        int experience = data.getInt(base + "experience", 0);
        int diamonds = data.getInt(base + "diamonds", 0);
        int gold = data.getInt(base + "golden_gifts", 0);
        if (emeralds + experience + diamonds + gold <= 0) return;
        data.set(base + "emeralds", 0);
        data.set(base + "experience", 0);
        data.set(base + "diamonds", 0);
        data.set(base + "golden_gifts", 0);
        if (emeralds > 0) give(player, new ItemStack(Material.EMERALD, emeralds));
        if (experience > 0) give(player, new ItemStack(Material.EXPERIENCE_BOTTLE, experience));
        if (diamonds > 0) give(player, new ItemStack(Material.DIAMOND, diamonds));
        for (int i = 0; i < gold; i++) give(player, plugin.getGoldenGiftManager().createGift());
        player.sendMessage("§6✦ §aВы получили награды, ожидавшие вас после выхода с сервера.");
        save();
    }

    private void give(Player player, ItemStack item) {
        if (item.getAmount() <= 0) return;
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        leftovers.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }

    public void save() {
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            data.save(temp);
            try {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить progress.yml: " + ex.getMessage());
            try { Files.deleteIfExists(temp.toPath()); } catch (IOException ignored) { }
        }
    }
}