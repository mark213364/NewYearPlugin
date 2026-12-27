package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.Chest;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import net.kyori.adventure.text.Component;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.configuration.file.YamlConfiguration;
import java.io.File;
import java.io.IOException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class TreasureHuntManager {
    private final NewYearPlugin plugin;
    private final NamespacedKey treasureChestKey;
    private final NamespacedKey spawnerItemKey;
    private BukkitTask scheduleTask;
    private BukkitTask expiryTask;
    private BukkitTask particleTask;
    private BukkitTask openingTask;
    private BukkitTask openedChestTask;
    private BossBar openingBossBar;
    private java.util.UUID openingPlayer;
    private long openingEndsAt;
    private boolean openingCompleted;
    private Location activeChest;
    private String eventRarity = "common";
    private final File stateFile;
    private final YamlConfiguration savedState;
    private long expiryAtMillis;

    public TreasureHuntManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.treasureChestKey = new NamespacedKey(plugin, "treasure_hunt_chest");
        this.spawnerItemKey = new NamespacedKey(plugin, "treasure_spawner_type");
        this.stateFile = new File(plugin.getDataFolder(), "treasure-hunt-state.yml");
        this.savedState = YamlConfiguration.loadConfiguration(stateFile);
    }

    public void start() {
        stopSchedule();
        restoreEventState();
        if (!plugin.getConfigManager().getSettings().getBoolean("treasure-hunt.enabled", true)) {
            return;
        }
        long interval = Math.max(1L,
                plugin.getConfigManager().getSettings().getLong("treasure-hunt.interval-minutes", 30L));
        scheduleTask = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnEvent,
                interval * 60L * 20L, interval * 60L * 20L);
        plugin.getLogger().info("Treasure Hunt scheduled every " + interval + " minutes.");
    }

    public void stopSchedule() {
        if (scheduleTask != null) {
            scheduleTask.cancel();
            scheduleTask = null;
        }
    }

    public boolean isActive() {
        return activeChest != null;
    }

    public Location getActiveChest() {
        return activeChest == null ? null : activeChest.clone();
    }

    public void spawnEvent() {
        if (isActive()) {
            Bukkit.broadcastMessage("§b❄ §fОхота за подарками: §7предыдущий сундук ещё не найден!");
            return;
        }
        Location location = findSpawnLocation();
        if (location == null) {
            plugin.getLogger().warning("Treasure Hunt: could not find a safe overworld location.");
            return;
        }

        Block block = location.getBlock();
        block.setType(Material.CHEST, false);
        BlockState state = block.getState();
        if (!(state instanceof Chest chest)) {
            block.setType(Material.AIR, false);
            return;
        }

        chest.getPersistentDataContainer().set(treasureChestKey, PersistentDataType.BYTE, (byte) 1);
        chest.update(true, false);
        activeChest = block.getLocation();

        Inventory inventory = chest.getBlockInventory();
        eventRarity = selectEventRarity();
        fillLoot(inventory);
        startChestEffects();

        long lifetime = Math.max(1L,
                plugin.getConfigManager().getSettings().getLong("treasure-hunt.lifetime-minutes", 15L));
        expiryAtMillis = System.currentTimeMillis() + lifetime * 60_000L;
        saveEventState();
        expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> removeChest(true),
                lifetime * 60L * 20L);

        broadcastSpawn(activeChest);
    }

    private Location findSpawnLocation() {
        List<World> worlds = Bukkit.getWorlds().stream()
                .filter(world -> world.getEnvironment() == World.Environment.NORMAL)
                .toList();
        if (worlds.isEmpty()) return null;

        int minRadius = Math.max(0, Math.min(4999, plugin.getConfigManager().getSettings()
                .getInt("treasure-hunt.min-radius", 150)));
        int maxRadius = Math.max(minRadius + 1, Math.min(5000, plugin.getConfigManager().getSettings()
                .getInt("treasure-hunt.max-radius", 1200)));

        for (int attempt = 0; attempt < 80; attempt++) {
            World world = worlds.get(ThreadLocalRandom.current().nextInt(worlds.size()));
            double angle = ThreadLocalRandom.current().nextDouble(0, Math.PI * 2);
            int radius = ThreadLocalRandom.current().nextInt(minRadius, Math.min(5000, maxRadius) + 1);
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            Block ground = world.getHighestBlockAt(x, z);
            Location candidate = ground.getLocation().add(0, 1, 0);
            Material groundType = ground.getType();

            if (!groundType.isSolid() || ground.isLiquid()
                    || !candidate.getBlock().isEmpty()
                    || !candidate.clone().add(0, 1, 0).getBlock().isEmpty()
                    || !world.getWorldBorder().isInside(candidate)
                    || hasAdjacentChest(candidate)) {
                continue;
            }
            String name = groundType.name();
            if (name.contains("LEAVES") || name.contains("ICE") || name.contains("CACTUS")
                    || name.contains("MAGMA") || name.contains("CAMPFIRE")) {
                continue;
            }
            return candidate;
        }
        return null;
    }

    private boolean hasAdjacentChest(Location location) {
        Block block = location.getBlock();
        return block.getRelative(1, 0, 0).getType() == Material.CHEST
                || block.getRelative(-1, 0, 0).getType() == Material.CHEST
                || block.getRelative(0, 0, 1).getType() == Material.CHEST
                || block.getRelative(0, 0, -1).getType() == Material.CHEST
                || block.getRelative(1, 0, 0).getType() == Material.TRAPPED_CHEST
                || block.getRelative(-1, 0, 0).getType() == Material.TRAPPED_CHEST
                || block.getRelative(0, 0, 1).getType() == Material.TRAPPED_CHEST
                || block.getRelative(0, 0, -1).getType() == Material.TRAPPED_CHEST;
    }

    private void startChestEffects() {
        cancelParticleTask();
        particleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (activeChest == null) {
                cancelParticleTask();
                return;
            }
            World world = activeChest.getWorld();
            if (world == null || !world.isChunkLoaded(activeChest.getBlockX() >> 4, activeChest.getBlockZ() >> 4)) {
                return;
            }
            Location effectLocation = activeChest.clone().add(0.5, 1.15, 0.5);
            world.spawnParticle(Particle.SNOWFLAKE, effectLocation, 18, 0.45, 0.35, 0.45, 0.01);
            world.spawnParticle(Particle.END_ROD, effectLocation, 3, 0.25, 0.25, 0.25, 0.005);
        }, 0L, 10L);
    }

    private void cancelParticleTask() {
        if (particleTask != null) {
            particleTask.cancel();
            particleTask = null;
        }
    }

    private void fillLoot(Inventory inventory) {
        var settings = plugin.getConfigManager().getSettings();
        String rarityPath = "treasure-hunt.event-rarities." + eventRarity;
        int min = Math.max(1, settings.getInt(rarityPath + ".loot-rolls-min",
                settings.getInt("treasure-hunt.loot-rolls-min", 4)));
        int max = Math.max(min, settings.getInt(rarityPath + ".loot-rolls-max",
                settings.getInt("treasure-hunt.loot-rolls-max", 7)));
        int rolls = ThreadLocalRandom.current().nextInt(min, max + 1);
        for (int i = 0; i < rolls; i++) {
            ItemStack item = rollLoot(eventRarity);
            if (item != null) inventory.addItem(item);
        }
    }

    private ItemStack rollLoot(String eventTier) {
        var settings = plugin.getConfigManager().getSettings();
        var section = settings.getConfigurationSection("treasure-hunt.loot");
        if (section == null) return null;

        int totalWeight = 0;
        for (String key : section.getKeys(false)) {
            if (settings.getString("treasure-hunt.loot." + key + ".pool", "common").equalsIgnoreCase(eventTier)) {
                totalWeight += Math.max(0, section.getInt(key + ".weight", 0));
            }
        }
        if (totalWeight <= 0) return null;
        int roll = ThreadLocalRandom.current().nextInt(totalWeight);
        String selected = null;
        for (String key : section.getKeys(false)) {
            if (!settings.getString("treasure-hunt.loot." + key + ".pool", "common").equalsIgnoreCase(eventTier)) continue;
            roll -= Math.max(0, section.getInt(key + ".weight", 0));
            if (roll < 0) { selected = key; break; }
        }
        if (selected == null) return null;

        String path = "treasure-hunt.loot." + selected;
        String type = settings.getString(path + ".type", "item").toLowerCase(Locale.ROOT);
        int amountMin = Math.max(1, settings.getInt(path + ".amount-min", 1));
        int amountMax = Math.max(amountMin, settings.getInt(path + ".amount-max", amountMin));
        int amount = ThreadLocalRandom.current().nextInt(amountMin, amountMax + 1);

        ItemStack item;
        if (type.equals("custom-potion")) {
            item = plugin.getPotionManager().createPotion(settings.getString(path + ".potion-id", ""));
            if (item == null) return null;
        } else if (type.equals("special-item")) {
            String specialId = settings.getString(path + ".item-id", "");
            if (specialId.equals("mega_bulldozer")) item = plugin.getCustomEnchantmentManager().createMegaBulldozer();
            else if (specialId.equals("gods_touch")) item = plugin.getCustomEnchantmentManager().createGodsTouch();
            else return null;
        } else if (type.equals("gift")) {
            item = plugin.getGiftManager().createGift();
            item.setAmount(Math.min(amount, item.getMaxStackSize()));
        } else {
            Material material = Material.matchMaterial(settings.getString(path + ".material", ""));
            if (material == null) return null;
            item = new ItemStack(material, Math.min(amount, material.getMaxStackSize()));
            if (material == Material.POTION && settings.contains(path + ".potion-type")) {
                org.bukkit.inventory.meta.PotionMeta potionMeta =
                        (org.bukkit.inventory.meta.PotionMeta) item.getItemMeta();
                if (potionMeta != null) {
                    try {
                        org.bukkit.potion.PotionType potionType = org.bukkit.potion.PotionType.valueOf(
                                settings.getString(path + ".potion-type", "WATER").toUpperCase(Locale.ROOT));
                        potionMeta.setBasePotionType(potionType);
                        item.setItemMeta(potionMeta);
                    } catch (IllegalArgumentException ex) {
                        plugin.getLogger().warning("Unknown potion type in treasure loot: " + path);
                    }
                }
            }
            if (type.equals("spawner")) {
                ItemMeta meta = item.getItemMeta();
                if (meta != null) {
                    String entity = settings.getString(path + ".entity", "ZOMBIE").toUpperCase(Locale.ROOT);
                    meta.getPersistentDataContainer().set(spawnerItemKey, PersistentDataType.STRING, entity);
                    meta.setDisplayName("§6Спавнер: §e" + entity);
                    item.setItemMeta(meta);
                }
            }
        }

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.hasLore() && meta.getLore() != null
                    ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            meta.setLore(lore);

            var enchants = settings.getConfigurationSection(path + ".enchants");
            if (enchants != null) {
                for (String enchantName : enchants.getKeys(false)) {
                    NamespacedKey key = NamespacedKey.minecraft(enchantName.toLowerCase(Locale.ROOT));
                    Enchantment enchantment = Registry.ENCHANTMENT.get(key);
                    if (enchantment != null) {
                        int level = Math.max(1, Math.min(3, enchants.getInt(enchantName, 1)));
                        meta.addEnchant(enchantment, level, true);
                    }
                }
            }
            item.setItemMeta(meta);
        }
        return item;
    }

    private String selectEventRarity() {
        var settings = plugin.getConfigManager().getSettings();
        String[] tiers = {"common", "uncommon", "rare", "epic", "legendary"};
        int total = 0;
        for (String tier : tiers) total += Math.max(0, settings.getInt("treasure-hunt.event-rarity-weights." + tier, 0));
        if (total <= 0) return "common";
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (String tier : tiers) {
            roll -= Math.max(0, settings.getInt("treasure-hunt.event-rarity-weights." + tier, 0));
            if (roll < 0) return tier;
        }
        return "common";
    }

    private void broadcastSpawn(Location location) {
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        Bukkit.broadcastMessage("§b§m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        Bukkit.broadcastMessage("§b❄ §f§lНОВОГОДНЯЯ ОХОТА §b❄");
        var settings = plugin.getConfigManager().getSettings();
        String rarityPath = "treasure-hunt.event-rarities." + eventRarity;
        String rarityName = settings.getString(rarityPath + ".name", "Обычная");
        String rarityColor = settings.getString(rarityPath + ".color", "§7");
        Bukkit.broadcastMessage("§fВ обычном мире появился §bпраздничный сундук§f!");
        Bukkit.broadcastMessage("§fРедкость ивента: " + rarityColor + "§l" + rarityName
                + " §8| §fЦенность добычи: " + rarityColor + rarityName);
        Bukkit.broadcastMessage("§bКоординаты: §fX: §b" + x + " §fY: §b" + y + " §fZ: §b" + z);
        Bukkit.broadcastMessage("§7Кто первым доберётся — тот сможет забрать лучшие находки!");
        Bukkit.broadcastMessage("§b§m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        for (var player : Bukkit.getOnlinePlayers()) {
            player.playSound(player.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.8f, 1.3f);
        }
    }


    /**
     * Starts the two-minute chest opening channel. Only one player can claim
     * the shared chest at a time; the player must remain nearby and online.
     */
    /**
     * Starts a global two-minute unlock. Player movement, damage, death,
     * world changes and disconnects do not interrupt the countdown.
     */
    public boolean startOpening(Player player) {
        if (!isActive() || activeChest == null) return false;
        if (openingCompleted) {
            openTreasureInventory(player);
            return true;
        }
        if (openingTask != null) {
            player.sendMessage("§b❄ §fСундук уже открывают! Осталось §e"
                    + Math.max(0L, (openingEndsAt - System.currentTimeMillis() + 999L) / 1000L)
                    + " §fсек.");
            return false;
        }
        if (!player.getWorld().equals(activeChest.getWorld())
                || player.getLocation().distanceSquared(activeChest.clone().add(0.5, 0.5, 0.5)) > 16.0) {
            player.sendMessage("§cПодойдите ближе к сундуку.");
            return false;
        }

        openingPlayer = player.getUniqueId();
        openingEndsAt = System.currentTimeMillis() + 180_000L;
        saveEventState();
        createOpeningBossBar();
        Bukkit.broadcastMessage("§b❄ §fИгрок §b" + player.getName()
                + " §fначал открывать праздничный сундук! §7(3 минуты)");
        player.sendMessage("§b❄ §fОткрытие началось! Через §e3 минуты §fсундук станет доступен всем.");
        openingTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (activeChest == null || !isTreasureChest(activeChest.getBlock())) {
                removeChest(false);
                return;
            }
            long remainingMillis = Math.max(0L, openingEndsAt - System.currentTimeMillis());
            long remaining = (remainingMillis + 999L) / 1000L;
            Player opener = openingPlayer == null ? null : Bukkit.getPlayer(openingPlayer);
            if (opener != null && opener.isOnline()) {
                opener.sendActionBar(Component.text("❄ Открытие сундука: " + remaining + " сек."));
            }
            updateOpeningBossBar(remainingMillis, 180_000L, "Откроется через");
            if (remaining <= 0L) {
                if (openingTask != null) {
                    openingTask.cancel();
                    openingTask = null;
                }
                openingCompleted = true;
                openingPlayer = null;
                expiryAtMillis = 0L;
                scheduleOpenedChestRemoval();
                saveEventState();
                Bukkit.broadcastMessage("§b❄ §aПраздничный сундук открыт! §fВсе игроки могут забрать добычу. §7Он исчезнет через 5 минут.");
                if (opener != null && opener.isOnline()) openTreasureInventory(opener);
            }
        }, 0L, 20L);
        return true;
    }

    private void openTreasureInventory(Player player) {
        if (activeChest == null || !isTreasureChest(activeChest.getBlock())) return;
        BlockState state = activeChest.getBlock().getState();
        if (state instanceof Chest chest) {
            player.openInventory(chest.getBlockInventory());
            player.sendMessage("§b❄ §aСундук открыт! Забирайте добычу.");
        }
    }

    public void cancelOpening(Player player, String message) {
        if (openingPlayer == null || player == null || !openingPlayer.equals(player.getUniqueId())) return;
        cancelOpening(message);
    }

    private void createOpeningBossBar() {
        hideOpeningBossBar();
        openingBossBar = Bukkit.createBossBar("§b❄ Сундук откроется через 03:00", BarColor.BLUE, BarStyle.SOLID);
        updateOpeningBossBar(180_000L, 180_000L, "Откроется через");
    }

    private void updateOpeningBossBar(long remainingMillis, long totalMillis, String label) {
        if (openingBossBar == null || activeChest == null) return;
        long seconds = Math.max(0L, (remainingMillis + 999L) / 1000L);
        openingBossBar.setTitle(String.format(Locale.ROOT,
                "§b❄ Сундук %s §f%02d:%02d", label, seconds / 60L, seconds % 60L));
        openingBossBar.setProgress(Math.max(0.0, Math.min(1.0,
                totalMillis <= 0L ? 0.0 : (double) remainingMillis / totalMillis)));
        double radius = plugin.getConfigManager().getSettings().getDouble("treasure-hunt.bossbar-radius", 40.0);
        double radiusSquared = Math.pow(Math.max(35.0, Math.min(50.0, radius)), 2.0);
        for (Player online : Bukkit.getOnlinePlayers()) {
            boolean nearby = online.getWorld().equals(activeChest.getWorld())
                    && online.getLocation().distanceSquared(activeChest.clone().add(0.5, 0.5, 0.5)) <= radiusSquared;
            if (nearby) {
                if (!openingBossBar.getPlayers().contains(online)) openingBossBar.addPlayer(online);
            } else {
                openingBossBar.removePlayer(online);
            }
        }
    }

    private void hideOpeningBossBar() {
        if (openingBossBar != null) {
            openingBossBar.removeAll();
            openingBossBar = null;
        }
    }

    private void scheduleOpenedChestRemoval() {
        cancelExpiry();
        if (openedChestTask != null) {
            openedChestTask.cancel();
            openedChestTask = null;
        }
        long lifetime = Math.max(1L,
                plugin.getConfigManager().getSettings().getLong("treasure-hunt.opened-lifetime-minutes", 5L));
        long lifetimeMillis = lifetime * 60_000L;
        if (expiryAtMillis <= System.currentTimeMillis()) expiryAtMillis = System.currentTimeMillis() + lifetimeMillis;
        openingEndsAt = expiryAtMillis;
        updateOpeningBossBar(lifetimeMillis, lifetimeMillis, "Исчезнет через");
        saveEventState();
        openedChestTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (activeChest == null || !isTreasureChest(activeChest.getBlock())) {
                removeChest(false);
                return;
            }
            long remaining = Math.max(0L, openingEndsAt - System.currentTimeMillis());
            updateOpeningBossBar(remaining, lifetimeMillis, "Исчезнет через");
            if (remaining <= 0L) {
                openedChestTask.cancel();
                openedChestTask = null;
                removeChest(true);
            }
        }, 0L, 20L);
    }

    public void cancelOpening(String message) {
        hideOpeningBossBar();
        if (openingTask != null) {
            openingTask.cancel();
            openingTask = null;
        }
        if (openingPlayer != null && message != null) {
            Player player = Bukkit.getPlayer(openingPlayer);
            if (player != null) player.sendMessage(message);
        }
        openingPlayer = null;
        openingEndsAt = 0L;
        openingCompleted = false;
        saveEventState();
    }

    public boolean isTreasureChest(Block block) {
        if (block == null || block.getType() != Material.CHEST) return false;
        BlockState state = block.getState();
        return state instanceof Chest chest
                && chest.getPersistentDataContainer().has(treasureChestKey, PersistentDataType.BYTE);
    }

    public boolean isTreasureInventory(Inventory inventory) {
        if (inventory == null || inventory.getLocation() == null) return false;
        return isTreasureChest(inventory.getLocation().getBlock());
    }

    public void checkEmptyNextTick() {
        if (activeChest == null) return;
        Location current = activeChest.clone();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (activeChest == null || !activeChest.equals(current)) return;
            Block block = current.getBlock();
            if (!isTreasureChest(block)) {
                activeChest = null;
                cancelExpiry();
                cancelParticleTask();
                return;
            }
            if (block.getState() instanceof Chest chest && chest.getBlockInventory().isEmpty() && !openingCompleted) {
                removeChest(false);
                Bukkit.broadcastMessage("§b❄ §fПраздничный сундук полностью разобран! До следующей охоты — 30 минут.");
            }
        });
    }

    public void removeChest(boolean expired) {
        cancelOpening(null);
        if (openedChestTask != null) {
            openedChestTask.cancel();
            openedChestTask = null;
        }
        if (activeChest != null) {
            Block block = activeChest.getBlock();
            if (isTreasureChest(block)) block.setType(Material.AIR, false);
            activeChest = null;
        }
        cancelExpiry();
        cancelParticleTask();
        hideOpeningBossBar();
        expiryAtMillis = 0L;
        savedState.set("active", false);
        try { savedState.save(stateFile); } catch (IOException ex) {
            plugin.getLogger().warning("Не удалось очистить состояние охоты: " + ex.getMessage());
        }
        if (expired) Bukkit.broadcastMessage("§b❄ §7Время поиска праздничного сундука истекло.");
    }

    private void cancelExpiry() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
    }

    public void stopEvent() {
        removeChest(false);
    }

    public void shutdown() {
        stopSchedule();
        saveEventState();
        cancelParticleTask();
        cancelExpiry();
        if (openingTask != null) { openingTask.cancel(); openingTask = null; }
        if (openedChestTask != null) { openedChestTask.cancel(); openedChestTask = null; }
        hideOpeningBossBar();
    }

    public void stop() {
        cancelOpening(null);
        stopSchedule();
        removeChest(false);
    }

    private void saveEventState() {
        savedState.set("active", activeChest != null);
        if (activeChest != null && activeChest.getWorld() != null) {
            savedState.set("world", activeChest.getWorld().getName());
            savedState.set("x", activeChest.getBlockX());
            savedState.set("y", activeChest.getBlockY());
            savedState.set("z", activeChest.getBlockZ());
            savedState.set("event-rarity", eventRarity);
            savedState.set("expiry-at", expiryAtMillis);
            savedState.set("opening-completed", openingCompleted);
            savedState.set("opening-deadline", openingTask == null ? 0L : openingEndsAt);
        }
        try {
            if (!stateFile.getParentFile().exists()) stateFile.getParentFile().mkdirs();
            savedState.save(stateFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить состояние охоты за подарками: " + ex.getMessage());
        }
    }

    private void restoreEventState() {
        if (activeChest != null || !savedState.getBoolean("active", false)) return;
        World world = Bukkit.getWorld(savedState.getString("world", ""));
        if (world == null) return;
        Location restored = new Location(world, savedState.getInt("x"), savedState.getInt("y"), savedState.getInt("z"));
        world.getChunkAt(restored.getBlockX() >> 4, restored.getBlockZ() >> 4).load();
        if (!isTreasureChest(restored.getBlock())) {
            savedState.set("active", false);
            saveEventState();
            return;
        }
        activeChest = restored;
        eventRarity = savedState.getString("event-rarity", "common");
        expiryAtMillis = savedState.getLong("expiry-at", 0L);
        openingCompleted = savedState.getBoolean("opening-completed", false);
        openingEndsAt = savedState.getLong("opening-deadline", 0L);
        startChestEffects();
        long now = System.currentTimeMillis();
        if (openingCompleted) {
            if (expiryAtMillis <= now) { removeChest(true); return; }
            scheduleOpenedChestRemoval();
            Bukkit.broadcastMessage("§b❄ §fВосстановлен открытый праздничный сундук.");
        } else if (openingEndsAt > now) {
            resumeOpeningAfterRestart();
            Bukkit.broadcastMessage("§b❄ §fВосстановлено открытие праздничного сундука.");
        } else {
            long remaining = Math.max(1L, expiryAtMillis - now);
            expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> removeChest(true), remaining / 50L);
            Bukkit.broadcastMessage("§b❄ §fВосстановлена активная охота за подарками.");
        }
    }

    private void resumeOpeningAfterRestart() {
        createOpeningBossBar();
        openingTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (activeChest == null || !isTreasureChest(activeChest.getBlock())) {
                removeChest(false);
                return;
            }
            long remaining = Math.max(0L, openingEndsAt - System.currentTimeMillis());
            updateOpeningBossBar(remaining, 180_000L, "Откроется через");
            if (remaining <= 0L) {
                openingTask.cancel();
                openingTask = null;
                openingCompleted = true;
                expiryAtMillis = 0L;
                scheduleOpenedChestRemoval();
                saveEventState();
                Bukkit.broadcastMessage("§b❄ §aПраздничный сундук открыт после восстановления события!");
            }
        }, 0L, 20L);
    }

    public void placeSpawner(Block block, ItemStack item) {
        if (item == null) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return;
        String entityName = meta.getPersistentDataContainer().get(spawnerItemKey, PersistentDataType.STRING);
        if (entityName == null) return;
        try {
            EntityType type = EntityType.valueOf(entityName);
            if (block.getState() instanceof CreatureSpawner spawner) {
                spawner.setSpawnedType(type);
                spawner.update(true, false);
            }
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Unknown treasure spawner entity: " + entityName);
        }
    }
}
