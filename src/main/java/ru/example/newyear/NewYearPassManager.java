package ru.example.newyear;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class NewYearPassManager {
    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;

    public NewYearPassManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "new-year-pass.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    private String base(UUID uuid) { return "players." + uuid + "."; }

    public int getXp(UUID uuid) { return data.getInt(base(uuid) + "xp", 0); }

    public int getLevel(UUID uuid) {
        int xp = getXp(uuid);
        int level = 0;
        while (level < 30 && xp >= xpForNextLevel(level)) {
            xp -= xpForNextLevel(level);
            level++;
        }
        return level;
    }

    public int getProgressXp(UUID uuid) {
        int xp = getXp(uuid);
        for (int level = 0; level < getLevel(uuid); level++) xp -= xpForNextLevel(level);
        return xp;
    }

    public int xpForNextLevel(int currentLevel) {
        return 100 + currentLevel * 25;
    }

    public void addXp(Player player, int amount, String reason) {
        if (amount <= 0) return;
        UUID uuid = player.getUniqueId();
        int oldLevel = getLevel(uuid);
        int total = Math.min(1000000, getXp(uuid) + amount);
        data.set(base(uuid) + "xp", total);
        int newLevel = getLevel(uuid);
        if (newLevel > oldLevel) {
            player.sendMessage("§6✦ §aНовогодний пропуск: §eуровень " + newLevel + "!");
            player.sendTitle("§6Пропуск повышен!", "§eУровень " + newLevel, 5, 35, 10);
        } else {
            player.sendMessage("§b+" + amount + " XP §7к новогоднему пропуску §8(" + reason + ")");
        }
        save();
    }

    public boolean isPremium(UUID uuid) {
        return data.getBoolean(base(uuid) + "premium", false);
    }

    public void setPremium(UUID uuid, boolean enabled) {
        data.set(base(uuid) + "premium", enabled);
        save();
    }

    public boolean isClaimed(UUID uuid, int level, boolean premium) {
        return data.getBoolean(base(uuid) + "claimed." + (premium ? "premium." : "free.") + level, false);
    }

    public boolean claim(Player player, int level, boolean premium) {
        UUID uuid = player.getUniqueId();
        if (level < 1 || level > 30 || getLevel(uuid) < level) return false;
        if (premium && !isPremium(uuid)) return false;
        if (isClaimed(uuid, level, premium)) return false;
        data.set(base(uuid) + "claimed." + (premium ? "premium." : "free.") + level, true);
        int count = premium ? 1 + level / 10 : 2 + level / 2;
        ItemStack reward = premium
                ? new ItemStack(level % 10 == 0 ? Material.DIAMOND : Material.GOLD_INGOT, count)
                : new ItemStack(level % 5 == 0 ? Material.DIAMOND : Material.EMERALD, count);
        player.getInventory().addItem(reward).values().forEach(item ->
                player.getWorld().dropItemNaturally(player.getLocation(), item));
        player.sendMessage("§aНаграда " + (premium ? "премиум" : "бесплатной") + " ветки за уровень " + level + " получена!");
        save();
        return true;
    }

    public void save() {
        try {
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            data.save(file);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить new-year-pass.yml: " + ex.getMessage());
        }
    }
}
