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
        GuiStyle.fill(inv);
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
        if (section == null) return "netherite_ingots";
        Map<String, Integer> weights = new LinkedHashMap<>();
        for (String key : section.getKeys(false)) {
            int weight = Math.max(0, settings.getInt("golden-roulette.rewards." + key + ".weight", 0));
            if (weight > 0) weights.put(key, weight);
        }
        int total = weights.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) return "netherite_ingots";
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (Map.Entry<String, Integer> entry : weights.entrySet()) {
            roll -= entry.getValue();
            if (roll < 0) return entry.getKey();
        }
        return "netherite_ingots";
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
        ItemStack preview;
        if (type.equals("artifact")) {
            preview = plugin.getArtifactManager().createItem(settings.getString(path + ".artifact-id", ""));
        } else if (type.equals("package")) {
            preview = new ItemStack(Material.BLACK_SHULKER_BOX);
            ItemMeta meta = preview.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(settings.getString(path + ".package", "").equalsIgnoreCase("armor")
                        ? "§8§lНезеритовая броня" : "§8§lНезеритовые инструменты");
                meta.setLore(List.of("§7Полный комплект", "§8Иконка рулетки — не выдаётся"));
                preview.setItemMeta(meta);
            }
            return preview;
        } else if (!potionId.isBlank()) {
            preview = plugin.getPotionManager().createPotion(potionId);
        } else {
            preview = new ItemStack(rewardMaterial(rewardId));
        }
        if (preview == null) preview = new ItemStack(Material.BARRIER);
        ItemMeta meta = preview.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§e" + settings.getString(path + ".display-name", russianRewardName(rewardId)));
            preview.setItemMeta(meta);
        }
        return preview;
    }

    private String russianRewardName(String id) {
        return switch (id) {
            case "sphere_athena" -> "Сфера Афины";
            case "sphere_abanta" -> "Сфера Абанты";
            case "sphere_skifa" -> "Сфера Скифа";
            case "sphere_iaso" -> "Сфера Иасо";
            case "sphere_epiona" -> "Сфера Эпиона";
            case "sphere_sorana" -> "Сфера Сорана";
            case "sphere_filona" -> "Сфера Филона";
            case "sphere_panakeia" -> "Сфера Панакеи";
            case "sphere_magma" -> "Сфера Магмы";
            case "sphere_theurgy" -> "Сфера Теургии";
            case "talisman_healer" -> "Талисман Лекаря";
            case "talisman_manes" -> "Талисман Манеса";
            case "talisman_krait" -> "Талисман Крайта";
            case "talisman_hephaestus" -> "Талисман Гефеста";
            case "talisman_fugu" -> "Талисман Фугу";
            case "talisman_aegis" -> "Талисман Эгида";
            case "talisman_dionysus" -> "Талисман Диониса";
            case "talisman_hauberka" -> "Талисман Хауберка";
            case "talisman_cobra" -> "Талисман Кобры";
            case "talisman_crusher" -> "Талисман Крушителя";
            case "firecracker_potion" -> "Хлопушка";
            case "paladin_potion" -> "Зелье Паладина";
            case "anger_potion" -> "Зелье Гнева";
            case "holy_water_potion" -> "Святая вода";
            case "assassin_potion" -> "Зелье Ассасина";
            case "ramashin_potion" -> "Зелье Рамашин";
            case "sleeping_potion" -> "Снотворное";
            case "netherite_armor_set" -> "Незеритовая броня";
            case "netherite_tools_set" -> "Незеритовые инструменты";
            case "netherite_ingots" -> "Незеритовые слитки";
            case "netherite_blocks" -> "Блоки незерита";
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
        var settings = plugin.getConfigManager().getSettings();
        String rewardType = settings.getString(path + ".type", "").toLowerCase(Locale.ROOT);
        String potionId = settings.getString(path + ".potion-id", "");
        List<ItemStack> prizes = new ArrayList<>();
        if (rewardType.equals("artifact")) {
            ItemStack item = plugin.getArtifactManager().createItem(settings.getString(path + ".artifact-id", ""));
            if (item != null && item.getType() != Material.BARRIER) prizes.add(item);
        } else if (rewardType.equals("package")) {
            String pack = settings.getString(path + ".package", "");
            if (pack.equalsIgnoreCase("armor")) {
                prizes.addAll(List.of(new ItemStack(Material.NETHERITE_HELMET), new ItemStack(Material.NETHERITE_CHESTPLATE),
                        new ItemStack(Material.NETHERITE_LEGGINGS), new ItemStack(Material.NETHERITE_BOOTS)));
            } else if (pack.equalsIgnoreCase("tools")) {
                prizes.addAll(List.of(new ItemStack(Material.NETHERITE_SWORD), new ItemStack(Material.NETHERITE_AXE),
                        new ItemStack(Material.NETHERITE_PICKAXE), new ItemStack(Material.NETHERITE_SHOVEL),
                        new ItemStack(Material.NETHERITE_HOE)));
            }
        } else if (!potionId.isBlank()) {
            ItemStack potion = plugin.getPotionManager().createPotion(potionId);
            if (potion != null) prizes.add(potion);
        } else {
            Material material = rewardMaterial(rewardId);
            prizes.add(new ItemStack(material, getRewardAmount(rewardId)));
        }
        for (ItemStack item : prizes) {
            Map<Integer, ItemStack> left = player.getInventory().addItem(item);
            left.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
        }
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