package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class ProgressManager {
    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<String, String> achievements = new LinkedHashMap<>();
    private final Map<String, Integer> thresholds = new LinkedHashMap<>();

    public ProgressManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "progress.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        registerAchievements();
        for (Player player : Bukkit.getOnlinePlayers()) applyTitle(player);
    }

    private void registerAchievements() {
        achievements.put("first_blood", "§cПервая кровь");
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
        thresholds.put("kills", 0);
        thresholds.put("treasures", 0);
        thresholds.put("snow_joins", 0);
        thresholds.put("grinch_kills", 0);
    }

    public void recordTreasureOpen(Player player, String eventId) {
        String marker = "players." + player.getUniqueId() + ".treasure_events." + eventId;
        if (data.getBoolean(marker)) return;
        data.set(marker, true);
        addStat(player, "treasures", 1);
    }

    public void addStat(Player player, String stat, int amount) {
        if (amount <= 0) return;
        String base = "players." + player.getUniqueId();
        int value = Math.max(0, data.getInt(base + ".stats." + stat, 0) + amount);
        data.set(base + ".name", player.getName());
        data.set(base + ".stats." + stat, value);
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
        if (online != null) checkAchievements(online, stat, value);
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
        } else if (stat.equals("treasures")) {
            if (value >= 1) unlock(player, "treasure_1", 3);
            if (value >= 10) unlock(player, "treasure_10", 10);
            if (value >= 25) unlock(player, "treasure_25", 25);
            if (value >= 50) unlock(player, "treasure_50", 50);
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
        } else if (stat.equals("snow_joins") && value >= 1) {
            unlock(player, "snow_1", 2);
        } else if (stat.equals("snow_hits")) {
            if (value >= 100) unlock(player, "snow_100", 8);
            if (value >= 500) unlock(player, "snow_500", 20);
            if (value >= 1000) unlock(player, "snow_1000", 40);
        } else if (stat.equals("grinch_kills")) {
            if (value >= 1) unlock(player, "grinch_1", 10);
            if (value >= 5) unlock(player, "grinch_5", 25);
            if (value >= 10) unlock(player, "grinch_10", 50);
            if (value >= 25) unlock(player, "grinch_25", 100);
        }
        updatePrestige(player);
    }

    private void checkOfflineAchievements(UUID uuid, String stat, int value) {
        if (stat.equals("kills")) {
            if (value >= 1) unlockOffline(uuid, "first_blood", 2);
            if (value >= 10) unlockOffline(uuid, "slayer_10", 5);
            if (value >= 50) unlockOffline(uuid, "slayer_50", 12);
            if (value >= 100) unlockOffline(uuid, "slayer_100", 20);
            if (value >= 250) unlockOffline(uuid, "slayer_250", 40);
            if (value >= 500) unlockOffline(uuid, "slayer_500", 60);
        }
        if (stat.equals("treasures")) {
            if (value >= 1) unlockOffline(uuid, "treasure_1", 3);
            if (value >= 10) unlockOffline(uuid, "treasure_10", 10);
            if (value >= 25) unlockOffline(uuid, "treasure_25", 25);
            if (value >= 50) unlockOffline(uuid, "treasure_50", 50);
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
        if (stat.equals("snow_joins") && value >= 1) unlockOffline(uuid, "snow_1", 2);
        if (stat.equals("snow_hits")) {
            if (value >= 100) unlockOffline(uuid, "snow_100", 8);
            if (value >= 500) unlockOffline(uuid, "snow_500", 20);
            if (value >= 1000) unlockOffline(uuid, "snow_1000", 40);
        }
        if (stat.equals("grinch_kills")) {
            if (value >= 1) unlockOffline(uuid, "grinch_1", 10);
            if (value >= 5) unlockOffline(uuid, "grinch_5", 25);
            if (value >= 10) unlockOffline(uuid, "grinch_10", 50);
            if (value >= 25) unlockOffline(uuid, "grinch_25", 100);
        }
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

    private void updatePrestige(Player player) {
        int kills = getStat(player.getUniqueId(), "kills");
        int boss = getStat(player.getUniqueId(), "grinch_kills");
        int prestige = boss >= 5 ? 3 : boss >= 1 ? 2 : kills >= 50 ? 1 : 0;
        String path = "players." + player.getUniqueId() + ".prestige";
        if (prestige > data.getInt(path, 0)) {
            data.set(path, prestige);
            player.sendMessage("§6✦ §eВаш престиж повышен до " + prestige + "!");
            applyTitle(player);
            save();
        }
    }

    public void applyTitle(Player player) {
        updatePrestige(player);
        int prestige = data.getInt("players." + player.getUniqueId() + ".prestige", 0);
        String title = switch (prestige) {
            case 3 -> "§6[§eЛегенда зимы§6] ";
            case 2 -> "§2[§aГроза Гринча§2] ";
            case 1 -> "§b[§3Ветеран§b] ";
            default -> "";
        };
        player.setPlayerListName(title + player.getName());
        player.setDisplayName(title + player.getName());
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
        return switch (getPrestige(uuid)) {
            case 3 -> "Легенда зимы";
            case 2 -> "Гроза Гринча";
            case 1 -> "Ветеран";
            default -> "";
        };
    }

    public List<String> getAchievementIds() {
        return new ArrayList<>(achievements.keySet());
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
        try {
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить progress.yml: " + ex.getMessage());
        }
    }
}