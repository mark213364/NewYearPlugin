package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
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
        List<String> oldHistory = config.getStringList("history." + uuid);
        config.set("balances." + uuid, current + amount);
        record(uuid, "income", amount, reason);
        if (!persist()) { config.set("balances." + uuid, current); config.set("history." + uuid, oldHistory); return false; }
        return true;
    }

    public boolean withdraw(java.util.UUID uuid, long amount, String reason) {
        if (amount <= 0 || getBalance(uuid) < amount) return false;
        long current = getBalance(uuid);
        List<String> oldHistory = config.getStringList("history." + uuid);
        config.set("balances." + uuid, current - amount);
        record(uuid, "expense", amount, reason);
        if (!persist()) { config.set("balances." + uuid, current); config.set("history." + uuid, oldHistory); return false; }
        return true;
    }

    public boolean transfer(Player from, Player to, long amount) {
        if (from.equals(to) || amount <= 0) return false;
        long fee = Math.max(0L, plugin.getConfigManager().getSettings().getLong("snowcoin.transfer-fee", 0L));
        return transferWithFee(from.getUniqueId(), to.getUniqueId(), amount, fee,
                "перевод игроку " + to.getName(), "перевод от " + from.getName());
    }

    public boolean transferBetween(java.util.UUID from, java.util.UUID to, long amount, String reason) {
        return transferWithFee(from, to, amount, 0L, reason, reason);
    }

    private boolean transferWithFee(java.util.UUID from, java.util.UUID to, long amount, long fee,
                                    String fromReason, String toReason) {
        if (from.equals(to) || amount <= 0 || fee < 0 || amount > Long.MAX_VALUE - fee) return false;
        long senderBalance = getBalance(from), recipientBalance = getBalance(to), total = amount + fee;
        if (senderBalance < total || Long.MAX_VALUE - recipientBalance < amount) return false;
        List<String> senderHistory = config.getStringList("history." + from);
        List<String> recipientHistory = config.getStringList("history." + to);
        config.set("balances." + from, senderBalance - total);
        config.set("balances." + to, recipientBalance + amount);
        record(from, "transfer-out", total, fromReason);
        record(to, "transfer-in", amount, toReason);
        if (!persist()) {
            config.set("balances." + from, senderBalance); config.set("balances." + to, recipientBalance);
            config.set("history." + from, senderHistory); config.set("history." + to, recipientHistory);
            return false;
        }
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

    public void save() { persist(); }

    private boolean persist() {
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            Files.createDirectories(file.getParentFile().toPath());
            config.save(temp);
            try { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING); }
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить snowcoin.yml: " + ex.getMessage());
            try { Files.deleteIfExists(temp.toPath()); } catch (IOException ignored) { }
            return false;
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
