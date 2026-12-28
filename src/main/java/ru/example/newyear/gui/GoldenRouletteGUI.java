package ru.example.newyear.gui;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;
import ru.example.newyear.NewYearPlugin;
import ru.example.newyear.util.TextUtil;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class GoldenRouletteGUI {
    private final NewYearPlugin plugin;
    private final Set<Inventory> inventories = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<UUID, BukkitTask> spins = new HashMap<>();
    private final Map<UUID, Inventory> spinInventories = new HashMap<>();

    public GoldenRouletteGUI(NewYearPlugin plugin) { this.plugin = plugin; }

    public void open(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, TextUtil.gradient(plugin.getConfigManager().getSettings().getString("golden-roulette.title", "✦ Золотая рулетка ✦")));
        inventories.add(inv);
        ItemStack info = new ItemStack(Material.GOLD_BLOCK);
        ItemMeta meta = info.getItemMeta();
        meta.setDisplayName("§6§lЗолотой подарок");
        meta.setLore(List.of("§7Нажмите, чтобы испытать удачу.", "§eРедкие награды ждут вас!"));
        info.setItemMeta(meta);
        inv.setItem(13, info);
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName("§eНазад в хаб");
        back.setItemMeta(backMeta);
        inv.setItem(22, back);
        player.openInventory(inv);
    }

    public boolean isInventory(Inventory inv) { return inventories.contains(inv); }

    public void click(Player player) {
        if (spins.containsKey(player.getUniqueId())) return;
        if (!plugin.getGoldenGiftManager().takeGift(player)) {
            player.sendMessage("§cУ вас нет золотого подарка.");
            return;
        }
        Inventory inv = player.getOpenInventory().getTopInventory();
        if (!isInventory(inv)) {
            inv = Bukkit.createInventory(null, 27, "§6✦ Золотая рулетка ✦");
            inventories.add(inv);
            player.openInventory(inv);
        }
        final Inventory rollingInventory = inv;
        final int[] step = {0};
        final String[] selected = {rollReward()};
        BukkitTask task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            step[0]++;
            selected[0] = rollReward();
            ItemStack icon = createRewardPreview(selected[0]);
            rollingInventory.setItem(13, icon);
            if (step[0] >= Math.max(1, plugin.getConfigManager().getSettings().getInt("golden-roulette.spin-steps", 22))) {
                BukkitTask current = spins.remove(player.getUniqueId());
                spinInventories.remove(player.getUniqueId());
                if (current != null) current.cancel();
                giveReward(player, selected[0]);
                player.sendTitle("§6ЗОЛОТАЯ РУЛЕТКА", "§eВаша награда: " + russianRewardName(selected[0]), 5, 50, 15);
                player.playSound(player.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        }, 0L, Math.max(1L, plugin.getConfigManager().getSettings().getLong("golden-roulette.spin-delay-ticks", 3L)));
        spins.put(player.getUniqueId(), task);
        spinInventories.put(player.getUniqueId(), rollingInventory);
    }

    private String rollReward() {
        var settings = plugin.getConfigManager().getSettings();
        var section = settings.getConfigurationSection("golden-roulette.rewards");
        Map<String, Integer> weights = new LinkedHashMap<>();
        if (section != null) {
            for (String key : section.getKeys(false)) {
                int weight = Math.max(0, settings.getInt("golden-roulette.rewards." + key + ".weight", 0));
                if (weight > 0) weights.put(key, weight);
            }
        }
        // Keep artifact rewards available even when an older settings.yml has not been updated.
        Map<String, Integer> defaultArtifacts = Map.ofEntries(
                Map.entry("artifact_frost", 1), Map.entry("artifact_snow_spirit", 2),
                Map.entry("artifact_wind", 2), Map.entry("artifact_quartz", 3),
                Map.entry("artifact_moon", 3), Map.entry("artifact_pure_energy", 2),
                Map.entry("artifact_pearl", 1), Map.entry("artifact_ice_heart", 1),
                Map.entry("artifact_golem", 1), Map.entry("artifact_ember_talisman", 3),
                Map.entry("artifact_swift_talisman", 2), Map.entry("artifact_guardian_talisman", 1),
                Map.entry("artifact_fortune_talisman", 3)
        );
        defaultArtifacts.forEach(weights::putIfAbsent);
        int total = weights.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return "diamond";
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) return entry.getKey();
        }
        return "diamond";
    }

    private String artifactId(String rewardId) {
        if (!rewardId.startsWith("artifact_")) return "";
        return rewardId.substring("artifact_".length());
    }

    private ItemStack createRewardPreview(String rewardId) {
        String path = "golden-roulette.rewards." + rewardId;
        var settings = plugin.getConfigManager().getSettings();
        String type = settings.getString(path + ".type", "").toLowerCase(Locale.ROOT);
        String potionId = settings.getString(path + ".potion-id", "");
        ItemStack preview = null;
        if (type.equals("artifact") || rewardId.startsWith("artifact_")) {
            String id = settings.getString(path + ".artifact-id", artifactId(rewardId));
            preview = plugin.getArtifactManager().createItem(id);
        } else if (type.equals("special-item")) {
            String id = settings.getString(path + ".item-id", "");
            if (id.equals("mega_bulldozer")) preview = plugin.getCustomEnchantmentManager().createMegaBulldozer();
            else if (id.equals("gods_touch")) preview = plugin.getCustomEnchantmentManager().createGodsTouch();
        } else if (type.equals("tier-tnt")) {
            preview = plugin.getTierTntManager().createItem(settings.getString(path + ".tier", "white"), 1);
        } else if (!potionId.isBlank()) {
            preview = plugin.getPotionManager().createPotion(potionId);
        }
        if (preview == null) preview = new ItemStack(rewardMaterial(rewardId));
        ItemMeta meta = preview.getItemMeta();
        if (meta != null) {
            String display = settings.getString(path + ".display-name", russianRewardName(rewardId));
            meta.setDisplayName("§e" + display);
            preview.setItemMeta(meta);
        }
        return preview;
    }

    private String russianRewardName(String id) {
        return switch (id) {
            case "artifact_frost" -> "Сфера вечной стужи";
            case "artifact_snow_spirit" -> "Сфера снежного духа";
            case "artifact_wind" -> "Сфера ветрового странника";
            case "artifact_quartz" -> "Сфера кварцевой стойкости";
            case "artifact_moon" -> "Сфера лунного света";
            case "artifact_pure_energy" -> "Сфера чистой энергии";
            case "artifact_pearl" -> "Сфера древней жемчужины";
            case "artifact_ice_heart" -> "Сфера ледяного сердца";
            case "artifact_golem" -> "Сфера каменного голема";
            case "artifact_ember_talisman" -> "Талисман тлеющего угля";
            case "artifact_swift_talisman" -> "Талисман быстрого шага";
            case "artifact_guardian_talisman" -> "Талисман хранителя";
            case "artifact_fortune_talisman" -> "Талисман удачи";
            case "nether_star" -> "Звезда Незера";
            case "trident" -> "Трезубец";
            case "netherite_ingot" -> "Незеритовый слиток";
            case "enchanted_golden_apple" -> "Зачарованное золотое яблоко";
            case "diamond_block" -> "Алмазный блок";
            case "totem" -> "Тотем бессмертия";
            case "emerald_block" -> "Изумрудный блок";
            case "diamond" -> "Алмазы";
            case "frost_rage_potion" -> "Эликсир ледяной ярости";
            case "winter_guard_potion" -> "Настой зимнего стража";
            case "hunter_focus_potion" -> "Зелье охотничьего фокуса";
            case "swift_wind_potion" -> "Настой быстрого ветра";
            case "miner_blessing_potion" -> "Благословение шахтёра";
            case "deep_breath_potion" -> "Дыхание глубин";
            case "healing_mist_potion" -> "Целебный туман";
            case "snow_runner_potion" -> "Эликсир снежного следопыта";
            case "guardian_ward_potion" -> "Оберег хранителя";
            case "lucky_harvest_potion" -> "Настой удачной добычи";
            case "ember_resolve_potion" -> "Решимость углей";
            case "night_scout_potion" -> "Зелье ночного разведчика";
            case "mega_bulldozer" -> "Мега-Бульдозер";
            case "gods_touch" -> "Божье касание";
            case "tnt_tier_white" -> "Белый динамит";
            case "tnt_tier_black" -> "Чёрный динамит";
            default -> id.replace('_', ' ');
        };
    }

    private Material rewardMaterial(String key) {
        String path = "golden-roulette.rewards." + key;
        Material material = Material.matchMaterial(plugin.getConfigManager().getSettings().getString(path + ".material", "POTION"));
        return material == null ? Material.POTION : material;
    }

    private int getRewardAmount(String rewardId) {
        var settings = plugin.getConfigManager().getSettings();
        var section = settings.getConfigurationSection("golden-roulette.rewards");
        if (section != null) {
            String path = "golden-roulette.rewards." + rewardId;
            int min = Math.max(1, settings.getInt(path + ".amount-min", settings.getInt(path + ".amount", 1)));
            int max = Math.max(min, settings.getInt(path + ".amount-max", min));
            return ThreadLocalRandom.current().nextInt(min, max + 1);
        }
        return 1;
    }

    private void giveReward(Player player, String rewardId) {
        String path = "golden-roulette.rewards." + rewardId;
        String rewardType = plugin.getConfigManager().getSettings().getString(path + ".type", "").toLowerCase(java.util.Locale.ROOT);
        String potionId = plugin.getConfigManager().getSettings().getString(path + ".potion-id", "");
        ItemStack item;
        if (rewardType.equals("artifact") || rewardId.startsWith("artifact_")) {
            String id = plugin.getConfigManager().getSettings().getString(path + ".artifact-id", artifactId(rewardId));
            item = plugin.getArtifactManager().createItem(id);
        } else if (rewardType.equals("tier-tnt")) {
            String tier = plugin.getConfigManager().getSettings().getString(path + ".tier", "white");
            item = plugin.getTierTntManager().createItem(tier, getRewardAmount(rewardId));
        } else if (rewardType.equals("special-item")) {
            String specialId = plugin.getConfigManager().getSettings().getString(path + ".item-id", "");
            if (specialId.equals("mega_bulldozer")) item = plugin.getCustomEnchantmentManager().createMegaBulldozer();
            else if (specialId.equals("gods_touch")) item = plugin.getCustomEnchantmentManager().createGodsTouch();
            else item = null;
        } else {
            item = potionId.isBlank()
                    ? new ItemStack(rewardMaterial(rewardId), getRewardAmount(rewardId))
                    : plugin.getPotionManager().createPotion(potionId);
        }
        if (item == null) item = new ItemStack(Material.POTION);
        Map<Integer, ItemStack> left = player.getInventory().addItem(item);
        left.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }

    public void stopAll() {
        for (Player player : Bukkit.getOnlinePlayers()) stop(player);
    }

    public void stop(Player player) {
        BukkitTask task = spins.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
            if (player.isOnline()) {
                Map<Integer, ItemStack> leftovers = player.getInventory().addItem(plugin.getGoldenGiftManager().createGift());
                leftovers.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
                player.sendMessage("§eРулетка отменена — золотой подарок возвращён.");
            }
        }
        spinInventories.remove(player.getUniqueId());
    }
}