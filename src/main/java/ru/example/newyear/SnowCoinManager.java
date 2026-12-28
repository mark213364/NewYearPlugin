package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

public final class SnowCoinManager {
    private final NewYearPlugin plugin;
    private final File file;
    private YamlConfiguration config;

    public SnowCoinManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "snowcoin.yml");
        if (!file.exists()) {
            plugin.saveResource("snowcoin.yml", false);
        }
        reload();
    }

    public void reload() {
        config = YamlConfiguration.loadConfiguration(file);
    }

    public long getBalance(java.util.UUID uuid) {
        return Math.max(0L, config.getLong("balances." + uuid, 0L));
    }

    public long getBalance(OfflinePlayer player) {
        return getBalance(player.getUniqueId());
    }

    public boolean deposit(java.util.UUID uuid, long amount, String reason) {
        if (amount <= 0) return false;
        long current = getBalance(uuid);
        if (Long.MAX_VALUE - current < amount) return false;
        config.set("balances." + uuid, current + amount);
        record(uuid, "income", amount, reason);
        save();
        return true;
    }

    public boolean withdraw(java.util.UUID uuid, long amount, String reason) {
        if (amount <= 0 || getBalance(uuid) < amount) return false;
        config.set("balances." + uuid, getBalance(uuid) - amount);
        record(uuid, "expense", amount, reason);
        save();
        return true;
    }

    public boolean transfer(Player from, Player to, long amount) {
        if (from.equals(to) || amount <= 0 || getBalance(from.getUniqueId()) < amount) return false;
        long fee = Math.max(0L, plugin.getConfigManager().getSettings().getLong("snowcoin.transfer-fee", 0L));
        if (amount > Long.MAX_VALUE - fee || getBalance(from.getUniqueId()) < amount + fee) return false;
        config.set("balances." + from.getUniqueId(), getBalance(from.getUniqueId()) - amount - fee);
        config.set("balances." + to.getUniqueId(), getBalance(to.getUniqueId()) + amount);
        record(from.getUniqueId(), "transfer-out", amount + fee, "перевод игроку " + to.getName());
        record(to.getUniqueId(), "transfer-in", amount, "перевод от " + from.getName());
        save();
        return true;
    }

    public java.util.List<java.util.Map.Entry<String, Long>> getTopBalances(int limit) {
        var section = config.getConfigurationSection("balances");
        if (section == null) return java.util.List.of();
        java.util.List<java.util.Map.Entry<String, Long>> rows = new java.util.ArrayList<>();
        for (String uuid : section.getKeys(false)) rows.add(java.util.Map.entry(uuid, getBalance(java.util.UUID.fromString(uuid))));
        rows.sort(java.util.Map.Entry.<String, Long>comparingByValue().reversed());
        return rows.stream().limit(Math.max(1, limit)).toList();
    }

    public long reward(String path) {
        int min = Math.max(0, config.getInt("rewards." + path + ".min", 0));
        int max = Math.max(min, config.getInt("rewards." + path + ".max", min));
        return min == max ? min : ThreadLocalRandom.current().nextLong(min, (long) max + 1L);
    }

    public long rewardMob(String entityType) {
        String path = "mobs." + entityType;
        if (!config.contains("rewards." + path)) path = "mobs.default";
        return reward(path);
    }

    public void rewardPlayer(Player player, long amount, String reason) {
        if (amount <= 0 || !deposit(player.getUniqueId(), amount, reason)) return;
        player.sendMessage("§b+" + String.format("%,d", amount) + " ❄ Снегокоинов §7(" + reason + ")");
    }

    public void save() {
        try {
            config.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить snowcoin.yml: " + ex.getMessage());
        }
    }

    private void record(java.util.UUID uuid, String type, long amount, String reason) {
        String path = "history." + uuid;
        java.util.List<String> entries = config.getStringList(path);
        entries.add(0, System.currentTimeMillis() + "|" + type + "|" + amount + "|" + reason);
        if (entries.size() > 20) entries = entries.subList(0, 20);
        config.set(path, entries);
    }
}
