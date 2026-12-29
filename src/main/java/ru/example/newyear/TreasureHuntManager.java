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
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.CreatureSpawner;
import org.bukkit.block.Chest;
import org.bukkit.block.TileState;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;

public class TreasureHuntManager {
    private final NewYearPlugin plugin;
    private final NamespacedKey treasureChestKey;
    private final NamespacedKey spawnerItemKey;
    private final TreasureGuardianManager guardianManager;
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
    private Location activeCenter;
    private final List<Location> activeChests = new ArrayList<>();
    private Inventory sharedTreasureInventory;
    private Location openingChest;
    private long openingDurationMillis = 180_000L;
    private String eventRarity = "common";
    private final File stateFile;
    private final YamlConfiguration savedState;
    private long expiryAtMillis;
    private long nextSpawnAtMillis;

    public TreasureHuntManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.treasureChestKey = new NamespacedKey(plugin, "treasure_hunt_chest");
        this.spawnerItemKey = new NamespacedKey(plugin, "treasure_spawner_type");
        this.guardianManager = new TreasureGuardianManager(plugin);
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
        long intervalTicks = interval * 60L * 20L;
        nextSpawnAtMillis = System.currentTimeMillis() + intervalTicks * 50L;
        scheduleTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            nextSpawnAtMillis = System.currentTimeMillis() + intervalTicks * 50L;
            spawnEvent();
        }, intervalTicks, intervalTicks);
        plugin.getLogger().info("Treasure Hunt scheduled every " + interval + " minutes.");
    }

    public void stopSchedule() {
        if (scheduleTask != null) {
            scheduleTask.cancel();
            scheduleTask = null;
        }
    }

    public long getDelaySeconds() {
        return nextSpawnAtMillis <= 0L || scheduleTask == null ? -1L
                : Math.max(0L, (nextSpawnAtMillis - System.currentTimeMillis()) / 1000L);
    }

    public boolean isActive() {
        return activeChest != null;
    }

    public Location getActiveChest() {
        return activeChest == null ? null : activeChest.clone();
    }

    public int getActiveChestCount() {
        return activeChests.isEmpty() ? (activeChest == null ? 0 : 1) : activeChests.size();
    }

    public void spawnEvent() {
        spawnEvent(null);
    }

    public void spawnEvent(String forcedRarity) {
        if (isActive()) {
            Bukkit.broadcastMessage("§b❄ §fОхота за подарками: §7предыдущая группа сундуков ещё не найдена!");
            return;
        }
        eventRarity = normalizeRarity(forcedRarity);
        if (eventRarity == null) {
            Bukkit.broadcastMessage("§cНеизвестная редкость охоты. Используйте common, uncommon, rare, epic или legendary.");
            return;
        }
        int chestCount = switch (eventRarity) {
            case "common", "uncommon" -> 1;
            case "rare" -> 2;
            case "epic" -> 3;
            default -> 4;
        };
        List<Location> locations = findGroupSpawnLocations(chestCount);
        if (locations.isEmpty()) {
            activeCenter = null;
            plugin.getLogger().warning("Treasure Hunt: could not find a safe flat location for the chest group.");
            return;
        }

        activeChests.clear();
        if (eventRarity.equals("rare") || eventRarity.equals("epic") || eventRarity.equals("legendary")) {
            placeRareHuntLandmark();
        }
        for (Location location : locations) {
            Block block = location.getBlock();
            block.setType(Material.ENDER_CHEST, false);
            if (block.getBlockData() instanceof Directional directional) {
                BlockFace face = directionFromCenter(location, locations);
                directional.setFacing(face);
                block.setBlockData(directional, false);
            }
            BlockState blockState = block.getState();
            if (!(blockState instanceof TileState tileState)) {
                for (Location placed : activeChests) placed.getBlock().setType(Material.AIR, false);
                activeChests.clear();
                return;
            }
            tileState.getPersistentDataContainer().set(treasureChestKey, PersistentDataType.BYTE, (byte) 1);
            tileState.update(true, false);
            activeChests.add(block.getLocation());

            // Re-read the live block state after placement/update, then persist the filled inventory.
            BlockState liveState = block.getState();
            if (!(liveState instanceof TileState)) {
                plugin.getLogger().severe("Treasure Hunt: placed chest lost its Chest block state at "
                        + block.getX() + " " + block.getY() + " " + block.getZ());
                block.setType(Material.AIR, false);
                activeChests.remove(block.getLocation());
                continue;
            }
            // Fill inventories one tick after every chest block has been placed.
            // This avoids later block/chest state updates overwriting an inventory populated mid-placement.
        }
        if (activeChests.isEmpty()) {
            plugin.getLogger().severe("Treasure Hunt: no chest blocks survived placement; event spawn aborted.");
            return;
        }
        // Все физические сундуки открывают один общий виртуальный инвентарь на 54 слота.
        sharedTreasureInventory = Bukkit.createInventory(null, 54, "§b❄ Сокровищница охоты");
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (activeChest == null || sharedTreasureInventory == null) return;
            fillLoot(sharedTreasureInventory);
            randomizeLootSlots();
            applyTreasureInventoryStyle(sharedTreasureInventory);
            saveEventState();
        });
        activeChest = activeChests.get(0).clone();
        openingCompleted = false;
        guardianManager.spawn(activeCenter, eventRarity);
        applyTreasureInventoryStyle(sharedTreasureInventory);
        openingDurationMillis = openingDurationForRarity();
        startChestEffects();

        long lifetime = Math.max(1L,
                plugin.getConfigManager().getSettings().getLong("treasure-hunt.lifetime-minutes", 15L));
        expiryAtMillis = System.currentTimeMillis() + lifetime * 60_000L;
        saveEventState();
        expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> removeChest(true),
                lifetime * 60L * 20L);

        broadcastSpawn(activeChest);
    }

    private String normalizeRarity(String requested) {
        if (requested == null || requested.isBlank() || requested.equalsIgnoreCase("random")) return selectEventRarity();
        return switch (requested.toLowerCase(Locale.ROOT)) {
            case "common", "обычный", "обычная" -> "common";
            case "uncommon", "необычный", "необычная" -> "uncommon";
            case "rare", "редкий", "редкая" -> "rare";
            case "epic", "эпический", "эпическая" -> "epic";
            case "legendary", "легендарный", "легендарная" -> "legendary";
            default -> null;
        };
    }

    private long openingDurationForRarity() {
        int minutes = Math.max(1, plugin.getConfigManager().getSettings()
                .getInt("treasure-hunt.event-rarities." + eventRarity + ".opening-minutes",
                        eventRarity.equals("common") || eventRarity.equals("uncommon") ? 2
                                : eventRarity.equals("rare") ? 3 : eventRarity.equals("epic") ? 4 : 5));
        return minutes * 60_000L;
    }

    private List<Location> findGroupSpawnLocations(int count) {
        BlockFace[] faces = count == 1
                ? new BlockFace[]{BlockFace.NORTH}
                : count == 2 ? new BlockFace[]{BlockFace.NORTH, BlockFace.SOUTH}
                : count == 3 ? new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH}
                : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST};
        int[][] offsets = {{0,-1},{1,0},{0,1},{-1,0}};
        for (int attempt = 0; attempt < 20; attempt++) {
            Location center = findSpawnLocation();
            if (center == null) return List.of();
            List<Location> result = new ArrayList<>();
            boolean valid = true;
            for (BlockFace face : faces) {
                int[] offset = switch (face) {
                    case NORTH -> offsets[0];
                    case EAST -> offsets[1];
                    case SOUTH -> offsets[2];
                    case WEST -> offsets[3];
                    default -> offsets[0];
                };
                int chestX = center.getBlockX() + offset[0];
                int chestZ = center.getBlockZ() + offset[1];
                Block ground = center.getWorld().getHighestBlockAt(chestX, chestZ);
                while (ground.getType() == Material.SNOW) ground = ground.getRelative(0, -1, 0);
                Location chestLoc = new Location(center.getWorld(), chestX, ground.getY() + 1, chestZ);
                Block target = chestLoc.getBlock();
                Block above = chestLoc.clone().add(0, 1, 0).getBlock();
                String groundName = ground.getType().name();
                if (!ground.getType().isSolid() || ground.isLiquid() || (!target.isEmpty() && target.getType() != Material.SNOW) || !above.isEmpty()
                        || !target.getWorld().getWorldBorder().isInside(chestLoc)
                        || groundName.contains("LEAVES") || groundName.contains("ICE")
                        || groundName.contains("CACTUS") || groundName.contains("MAGMA")
                        || groundName.contains("CAMPFIRE")) {
                    valid = false;
                    break;
                }
                result.add(chestLoc);
            }
            if (valid) {
                activeCenter = center.clone();
                return result;
            }
        }
        return List.of();
    }

    private BlockFace directionFromCenter(Location location, List<Location> group) {
        // Порядок позиций: север, восток, юг, запад; центр креста остаётся пустым.
        int index = group.indexOf(location);
        return switch (group.size()) {
            case 1 -> BlockFace.NORTH;
            case 2 -> index == 0 ? BlockFace.NORTH : BlockFace.SOUTH;
            case 3 -> switch (index) {
                case 0 -> BlockFace.NORTH;
                case 1 -> BlockFace.EAST;
                default -> BlockFace.SOUTH;
            };
            default -> switch (index) {
                case 0 -> BlockFace.NORTH;
                case 1 -> BlockFace.EAST;
                case 2 -> BlockFace.SOUTH;
                default -> BlockFace.WEST;
            };
        };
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

        // Сканируем загруженные чанки. Расстояние считаем от реального спавна мира,
        // а если кольцо min/max пустое — используем загруженные чанки ближе к спавну.
        List<Chunk> candidates = new ArrayList<>();
        List<Chunk> fallbackCandidates = new ArrayList<>();
        for (World world : worlds) {
            Location worldSpawn = world.getSpawnLocation();
            for (Chunk chunk : world.getLoadedChunks()) {
                int x = (chunk.getX() << 4) + 8;
                int z = (chunk.getZ() << 4) + 8;
                long dx = (long) x - worldSpawn.getBlockX();
                long dz = (long) z - worldSpawn.getBlockZ();
                long radiusSquared = dx * dx + dz * dz;
                fallbackCandidates.add(chunk);
                if (radiusSquared >= (long) minRadius * minRadius
                        && radiusSquared <= (long) maxRadius * maxRadius) candidates.add(chunk);
            }
        }
        if (candidates.isEmpty()) candidates.addAll(fallbackCandidates);
        if (candidates.isEmpty()) return null;

        Collections.shuffle(candidates);
        int checks = Math.min(500, candidates.size() * 8);
        for (int attempt = 0; attempt < checks; attempt++) {
            Chunk chunk = candidates.get(attempt % candidates.size());
            World world = chunk.getWorld();
            int x = (chunk.getX() << 4) + ThreadLocalRandom.current().nextInt(16);
            int z = (chunk.getZ() << 4) + ThreadLocalRandom.current().nextInt(16);
            Block ground = world.getHighestBlockAt(x, z);
            while (ground.getType() == Material.SNOW) ground = ground.getRelative(0, -1, 0);
            Location candidate = ground.getLocation().add(0, 1, 0);
            Material groundType = ground.getType();

            if (!groundType.isSolid() || ground.isLiquid()
                    || (!candidate.getBlock().isEmpty() && candidate.getBlock().getType() != Material.SNOW)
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

    private void placeRareHuntLandmark() {
        if (activeCenter == null || activeCenter.getWorld() == null) return;
        World world = activeCenter.getWorld();
        int x = activeCenter.getBlockX();
        int y = activeCenter.getBlockY();
        int z = activeCenter.getBlockZ();

        // Площадка 3x3 под сундуками; маяк стоит в центре над ней.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getBlockAt(x + dx, y - 1, z + dz).setType(Material.DIAMOND_BLOCK, false);
            }
        }
        world.getBlockAt(x, y, z).setType(Material.BEACON, false);
    }

    public boolean isProtectedStructureBlock(Block block) {
        if (block == null || activeCenter == null || !block.getWorld().equals(activeCenter.getWorld())) return false;
        int dx = block.getX() - activeCenter.getBlockX();
        int dy = block.getY() - activeCenter.getBlockY();
        int dz = block.getZ() - activeCenter.getBlockZ();
        return (dy == -1 && Math.abs(dx) <= 1 && Math.abs(dz) <= 1)
                || (dx == 0 && dy == 0 && dz == 0
                    && (block.getType() == Material.BEACON || block.getType() == Material.AIR));
    }

    private void removeRareHuntLandmark() {
        if (activeCenter == null || activeCenter.getWorld() == null) return;
        World world = activeCenter.getWorld();
        int x = activeCenter.getBlockX();
        int y = activeCenter.getBlockY();
        int z = activeCenter.getBlockZ();
        if (world.getBlockAt(x, y, z).getType() == Material.BEACON) {
            world.getBlockAt(x, y, z).setType(Material.AIR, false);
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Block block = world.getBlockAt(x + dx, y - 1, z + dz);
                if (block.getType() == Material.DIAMOND_BLOCK) block.setType(Material.AIR, false);
            }
        }
        activeCenter = null;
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
                || block.getRelative(0, 0, -1).getType() == Material.TRAPPED_CHEST
                || block.getRelative(1, 0, 0).getType() == Material.ENDER_CHEST
                || block.getRelative(-1, 0, 0).getType() == Material.ENDER_CHEST
                || block.getRelative(0, 0, 1).getType() == Material.ENDER_CHEST
                || block.getRelative(0, 0, -1).getType() == Material.ENDER_CHEST;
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
            for (Location chestLocation : activeChests.isEmpty() ? List.of(activeChest) : activeChests) {
                Location effectLocation = chestLocation.clone().add(0.5, 1.15, 0.5);
                world.spawnParticle(Particle.SNOWFLAKE, effectLocation, 12, 0.35, 0.3, 0.35, 0.01);
                world.spawnParticle(Particle.END_ROD, effectLocation, 2, 0.2, 0.2, 0.2, 0.005);
            }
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
        int inserted = 0;
        for (int i = 0; i < rolls; i++) {
            ItemStack item = rollLoot(eventRarity);
            if (item == null) {
                plugin.getLogger().warning("Treasure Hunt: loot roll " + (i + 1)
                        + " returned no item for tier " + eventRarity + ".");
                continue;
            }
            int slot = firstFreeTreasureSlot(inventory);
            if (slot >= 0) { inventory.setItem(slot, item); inserted++; }
            else plugin.getLogger().warning("Treasure Hunt: no free loot slot for " + item.getType());
        }
        if (inserted == 0) {
            // Never leave an event chest empty if a custom loot entry is malformed.
            inventory.setItem(22, new ItemStack(Material.EMERALD, 3));
            plugin.getLogger().severe("Treasure Hunt: configured loot generated no items for " + eventRarity
                    + " chest; inserted emergency emerald fallback. Check treasure-hunt.loot in settings.yml.");
        }
    }

    private ItemStack rollLoot(String eventTier) {
        var settings = plugin.getConfigManager().getSettings();
        var section = settings.getConfigurationSection("treasure-hunt.loot");
        if (section == null) return null;

        List<String> eligible = new ArrayList<>();
        int totalWeight = 0;
        List<String> allowedPools = switch (eventTier.toLowerCase(Locale.ROOT)) {
            case "common" -> List.of("common");
            case "uncommon" -> List.of("uncommon", "common");
            case "rare" -> List.of("rare", "uncommon");
            case "epic" -> List.of("epic", "rare");
            case "legendary" -> List.of("legendary", "epic", "rare");
            default -> List.of("common");
        };
        for (String key : section.getKeys(false)) {
            String pool = lootPoolForKey(settings, key);
            int weight = Math.max(0, settings.getInt("treasure-hunt.loot." + key + ".weight", 0));
            if (allowedPools.contains(pool.toLowerCase(Locale.ROOT)) && weight > 0) {
                eligible.add(key);
                totalWeight += weight;
            }
        }
        // If a server has an older customized settings.yml with an incomplete
        // high-tier pool, fill from the nearest lower tier rather than creating empty chests.
        if (eligible.isEmpty()) {
            List<String> fallbackTiers = switch (eventTier) {
                case "legendary" -> List.of("epic", "rare", "uncommon", "common");
                case "epic" -> List.of("rare", "uncommon", "common");
                case "rare" -> List.of("uncommon", "common");
                case "uncommon" -> List.of("common");
                default -> List.of();
            };
            String fallbackTier = "none";
            for (String candidateTier : fallbackTiers) {
                for (String key : section.getKeys(false)) {
                    String pool = lootPoolForKey(settings, key);
                    int weight = Math.max(0, settings.getInt("treasure-hunt.loot." + key + ".weight", 0));
                    if (pool.equalsIgnoreCase(candidateTier) && weight > 0) {
                        eligible.add(key);
                        totalWeight += weight;
                    }
                }
                if (!eligible.isEmpty()) {
                    fallbackTier = candidateTier;
                    break;
                }
            }
            if (eligible.isEmpty()) {
                for (String key : section.getKeys(false)) {
                    int weight = Math.max(0, settings.getInt("treasure-hunt.loot." + key + ".weight", 0));
                    if (weight > 0) {
                        eligible.add(key);
                        totalWeight += weight;
                    }
                }
                fallbackTier = "all configured";
            }
            if (eligible.isEmpty()) {
                plugin.getLogger().severe("Treasure Hunt: no positive-weight loot entries found in settings.yml.");
                return null;
            }
            plugin.getLogger().warning("Treasure Hunt: tier " + eventTier + " has no matching loot; using " + fallbackTier + " pool.");
        }
        int roll = ThreadLocalRandom.current().nextInt(totalWeight);
        String selected = null;
        for (String key : eligible) {
            roll -= Math.max(0, settings.getInt("treasure-hunt.loot." + key + ".weight", 0));
            if (roll < 0) { selected = key; break; }
        }
        if (selected == null) return null;

        String path = "treasure-hunt.loot." + selected;
        String type = settings.getString(path + ".type", "item").toLowerCase(Locale.ROOT);
        int amountMin = Math.max(1, settings.getInt(path + ".amount-min", 1));
        int amountMax = Math.max(amountMin, settings.getInt(path + ".amount-max", amountMin));
        int amount = ThreadLocalRandom.current().nextInt(amountMin, amountMax + 1);

        ItemStack item;
        if (type.equals("tier-tnt")) {
            item = plugin.getTierTntManager().createItem(settings.getString(path + ".tier", "white"), amount);
            if (item == null) return null;
        } else if (type.equals("custom-potion")) {
            item = plugin.getPotionManager().createPotion(settings.getString(path + ".potion-id", ""));
            if (item == null) return null;
        } else if (type.equals("winter-consumable")) {
            item = plugin.getWinterConsumablesManager().createItem(settings.getString(path + ".item-id", ""));
            if (item == null) return null;
        } else if (type.equals("special-item")) {
            String specialId = settings.getString(path + ".item-id", "");
            if (specialId.equals("mega_bulldozer")) item = plugin.getCustomEnchantmentManager().createMegaBulldozer();
            else if (specialId.equals("gods_touch")) item = plugin.getCustomEnchantmentManager().createGodsTouch();
            else return null;
        } else if (type.equals("gift")) {
            item = plugin.getGiftManager().createGift();
            item.setAmount(Math.min(amount, item.getMaxStackSize()));
        } else if (type.equals("golden-gift")) {
            item = plugin.getGoldenGiftManager().createGift();
        } else if (type.equals("artifact")) {
            item = plugin.getArtifactManager().createItem(settings.getString(path + ".artifact-id", ""));
            if (item == null || item.getType() == Material.BARRIER) return null;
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
            // Event loot uses hidden vanilla enchantment glint with a unified, styled lore list.
            plugin.getCustomEnchantmentManager().refreshEnchantmentLore(item);
        }
        return item;
    }

    private String lootPoolForKey(org.bukkit.configuration.file.FileConfiguration settings, String key) {
        String path = "treasure-hunt.loot." + key;
        String pool = settings.getString(path + ".pool");
        if (pool == null || pool.isBlank()) pool = settings.getString(path + ".rarity", "common");
        return switch (pool.toLowerCase(Locale.ROOT)) {
            case "обычный", "обычная", "common" -> "common";
            case "необычный", "необычная", "uncommon" -> "uncommon";
            case "редкий", "редкая", "rare" -> "rare";
            case "эпический", "эпическая", "epic" -> "epic";
            case "легендарный", "легендарная", "legendary" -> "legendary";
            default -> "common";
        };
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

    private String rarityDisplayName(String rarity) {
        return switch (rarity) {
            case "uncommon" -> "Необычная";
            case "rare" -> "Редкая";
            case "epic" -> "Эпическая";
            case "legendary" -> "Легендарная";
            default -> "Обычная";
        };
    }

    private String rarityDisplayColor(String rarity) {
        return switch (rarity) {
            case "uncommon" -> "§a";
            case "rare" -> "§b";
            case "epic" -> "§d";
            case "legendary" -> "§6";
            default -> "§7";
        };
    }

    private void broadcastSpawn(Location location) {
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        Bukkit.broadcastMessage("§b§m━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        Bukkit.broadcastMessage("§b❄ §f§lНОВОГОДНЯЯ ОХОТА §b❄");
        var settings = plugin.getConfigManager().getSettings();
        String rarityPath = "treasure-hunt.event-rarities." + eventRarity;
        String rarityName = settings.getString(rarityPath + ".name", rarityDisplayName(eventRarity));
        String rarityColor = settings.getString(rarityPath + ".color", rarityDisplayColor(eventRarity));
        Bukkit.broadcastMessage("§fВ обычном мире появилась группа из §b" + activeChests.size() + " сундуков§f!");
        Bukkit.broadcastMessage("§fРедкость ивента: " + rarityColor + "§l" + rarityName
                + " §8| §fЦенность добычи: " + rarityColor + "§l" + rarityName);
        Bukkit.broadcastMessage("§fВремя открытия всей группы: §e" + (openingDurationMillis / 60_000L) + " мин.");
        for (int i = 0; i < activeChests.size(); i++) {
            Location chest = activeChests.get(i);
            Bukkit.broadcastMessage("§bСундук " + (i + 1) + ": §fX: §b" + chest.getBlockX()
                    + " §fY: §b" + chest.getBlockY() + " §fZ: §b" + chest.getBlockZ());
        }
        Bukkit.broadcastMessage("§7Нажмите на любой сундук, чтобы запустить общее открытие всей группы!");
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
        return startOpening(player, activeChest == null ? null : activeChest.getBlock());
    }

    public boolean startOpening(Player player, Block clickedChest) {
        if (!isActive() || activeChest == null || clickedChest == null || !isTreasureChest(clickedChest)) return false;
        if (openingCompleted) {
            openTreasureInventory(player, clickedChest);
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
        openingChest = clickedChest.getLocation();
        openingDurationMillis = openingDurationForRarity();
        openingEndsAt = System.currentTimeMillis() + openingDurationMillis;
        saveEventState();
        createOpeningBossBar();
        long minutes = openingDurationMillis / 60_000L;
        Bukkit.broadcastMessage("§b❄ §fИгрок §b" + player.getName()
                + " §fначал открывать всю группу праздничных сундуков! §7(" + minutes + " мин.)");
        player.sendMessage("§b❄ §fОткрытие всей группы началось! Через §e" + minutes
                + " мин. §fвсе сундуки станут доступны.");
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
            updateOpeningBossBar(remainingMillis, openingDurationMillis, "Откроется через");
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
                Bukkit.broadcastMessage("§b❄ §aВсе праздничные сундуки открыты! §fЗабирайте добычу из любого сундука. §7Они исчезнут через 5 минут.");
                // Не открываем инвентарь автоматически: после разблокировки игроки
                // сами нажимают на любой сундук группы, чтобы открыть его.
            }
        }, 0L, 20L);
        return true;
    }

    private void openTreasureInventory(Player player, Block selectedBlock) {
        if (selectedBlock == null || !isTreasureChest(selectedBlock) || sharedTreasureInventory == null) return;
        player.openInventory(sharedTreasureInventory);
        player.sendMessage("§b❄ §aОбщий сундук охоты открыт! Вся добыча находится в одном хранилище.");
    }

    private static final int[] TREASURE_LOOT_SLOTS = {
            10,11,12,13,14,15,16, 19,20,21,22,23,24,25,
            28,29,30,31,32,33,34, 37,38,39,40,41,42,43
    };

    private int firstFreeTreasureSlot(Inventory inventory) {
        for (int slot : TREASURE_LOOT_SLOTS) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) return slot;
        }
        return -1;
    }

    public boolean isTreasureDecorationSlot(int slot) {
        for (int lootSlot : TREASURE_LOOT_SLOTS) if (lootSlot == slot) return false;
        return slot >= 0 && slot < 54;
    }

    private void applyTreasureInventoryStyle(Inventory inventory) {
        if (inventory == null) return;
        List<ItemStack> items = new ArrayList<>();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && !item.getType().isAir() && item.getType() != Material.BLACK_STAINED_GLASS_PANE && item.getType() != Material.LIGHT_BLUE_STAINED_GLASS_PANE && item.getType() != Material.BLUE_STAINED_GLASS_PANE && item.getType() != Material.GRAY_STAINED_GLASS_PANE) items.add(item.clone());
        }
        inventory.clear();
        ItemStack border = new ItemStack(Material.BLUE_STAINED_GLASS_PANE);
        ItemMeta borderMeta = border.getItemMeta();
        if (borderMeta != null) { borderMeta.setDisplayName(" "); border.setItemMeta(borderMeta); }
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) { fillerMeta.setDisplayName(" "); filler.setItemMeta(fillerMeta); }
        for (int slot = 0; slot < 54; slot++) {
            if (!isTreasureDecorationSlot(slot)) continue;
            int row = slot / 9, column = slot % 9;
            inventory.setItem(slot, (row == 0 || row == 5 || column == 0 || column == 8 ? border : filler).clone());
        }
        Collections.shuffle(items);
        for (ItemStack item : items) { int slot = firstFreeTreasureSlot(inventory); if (slot < 0) break; inventory.setItem(slot, item); }
    }

    private void randomizeLootSlots() {
        if (sharedTreasureInventory == null) return;
        List<ItemStack> items = new ArrayList<>();
        for (int slot : TREASURE_LOOT_SLOTS) {
            ItemStack item = sharedTreasureInventory.getItem(slot);
            if (item != null && !item.getType().isAir()) items.add(item.clone());
            sharedTreasureInventory.setItem(slot, null);
        }
        Collections.shuffle(items);
        List<Integer> slots = new ArrayList<>();
        for (int slot : TREASURE_LOOT_SLOTS) slots.add(slot);
        Collections.shuffle(slots);
        for (int i = 0; i < items.size() && i < slots.size(); i++) sharedTreasureInventory.setItem(slots.get(i), items.get(i));
    }
    public void persistSharedInventory() {
        if (sharedTreasureInventory != null && activeChest != null) saveEventState();
    }

    public void cancelOpening(Player player, String message) {
        if (openingPlayer == null || player == null || !openingPlayer.equals(player.getUniqueId())) return;
        cancelOpening(message);
    }

    private void createOpeningBossBar() {
        hideOpeningBossBar();
        long duration = Math.max(60_000L, openingDurationMillis);
        long seconds = duration / 1000L;
        openingBossBar = Bukkit.createBossBar(String.format(Locale.ROOT,
                "§b❄ Сундуки откроются через %02d:%02d", seconds / 60L, seconds % 60L), BarColor.BLUE, BarStyle.SOLID);
        updateOpeningBossBar(duration, duration, "Откроются через");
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
        if (block == null || (block.getType() != Material.ENDER_CHEST && block.getType() != Material.CHEST)) return false;
        BlockState state = block.getState();
        return state instanceof TileState tileState
                && tileState.getPersistentDataContainer().has(treasureChestKey, PersistentDataType.BYTE);
    }

    public boolean isTreasureInventory(Inventory inventory) {
        return inventory != null && inventory == sharedTreasureInventory;
    }

    public void checkEmptyNextTick() {
        if (activeChest == null) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (activeChest == null) return;
            persistSharedInventory();
            boolean allEmpty = true;
            if (sharedTreasureInventory != null) {
                for (int slot : TREASURE_LOOT_SLOTS) {
                    ItemStack item = sharedTreasureInventory.getItem(slot);
                    if (item != null && !item.getType().isAir()) { allEmpty = false; break; }
                }
            }
            if (allEmpty && !openingCompleted) {
                removeChest(false);
                Bukkit.broadcastMessage("§b❄ §fВсе праздничные сундуки разобраны! До следующей охоты — 30 минут.");
            }
        });
    }

    public void removeChest(boolean expired) {
        cancelOpening(null);
        if (openedChestTask != null) {
            openedChestTask.cancel();
            openedChestTask = null;
        }
        removeRareHuntLandmark();
        guardianManager.clear();
        for (Location location : new ArrayList<>(activeChests)) {
            Block block = location.getBlock();
            if (isTreasureChest(block)) block.setType(Material.AIR, false);
        }
        activeChests.clear();
        sharedTreasureInventory = null;
        if (activeChest != null && activeChests.isEmpty()) {
            Block legacyBlock = activeChest.getBlock();
            if (isTreasureChest(legacyBlock)) legacyBlock.setType(Material.AIR, false);
        }
        activeChest = null;
        activeCenter = null;
        openingChest = null;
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
        guardianManager.clear();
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
            if (activeCenter != null) {
                savedState.set("center-x", activeCenter.getBlockX());
                savedState.set("center-y", activeCenter.getBlockY());
                savedState.set("center-z", activeCenter.getBlockZ());
            }
            List<String> chestCoords = new ArrayList<>();
            for (Location location : activeChests) {
                chestCoords.add(location.getBlockX() + "," + location.getBlockY() + "," + location.getBlockZ());
            }
            savedState.set("chests", chestCoords);
            savedState.set("event-rarity", eventRarity);
            savedState.set("expiry-at", expiryAtMillis);
            savedState.set("opening-completed", openingCompleted);
            savedState.set("opening-deadline", openingTask == null ? 0L : openingEndsAt);
            if (sharedTreasureInventory != null) {
                savedState.set("shared-inventory", Arrays.asList(sharedTreasureInventory.getContents()));
            }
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
        activeChests.clear();
        List<String> savedChests = savedState.getStringList("chests");
        if (savedChests.isEmpty()) {
            activeChests.add(restored);
        } else {
            for (String encoded : savedChests) {
                try {
                    String[] parts = encoded.split(",");
                    Location location = new Location(world, Integer.parseInt(parts[0]),
                            Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                    world.getChunkAt(location.getBlockX() >> 4, location.getBlockZ() >> 4).load();
                    if (isTreasureChest(location.getBlock())) activeChests.add(location);
                } catch (RuntimeException ignored) { }
            }
        }
        if (activeChests.isEmpty()) {
            savedState.set("active", false);
            saveEventState();
            return;
        }
        activeChest = activeChests.get(0).clone();
        if (savedState.contains("center-x")) {
            activeCenter = new Location(world, savedState.getInt("center-x"), savedState.getInt("center-y"), savedState.getInt("center-z"));
        }
        sharedTreasureInventory = Bukkit.createInventory(null, 54, "§b❄ Сундук охоты");
        List<?> storedItems = savedState.getList("shared-inventory");
        if (storedItems != null) {
            for (int slot = 0; slot < Math.min(54, storedItems.size()); slot++) {
                Object stored = storedItems.get(slot);
                if (stored instanceof ItemStack item) sharedTreasureInventory.setItem(slot, item);
            }
        } else {
            // Совместимость с активными событиями, сохранёнными старой версией плагина.
            for (Location chestLocation : activeChests) {
                if (chestLocation.getBlock().getState() instanceof Chest chest) {
                    for (ItemStack item : chest.getBlockInventory().getContents()) {
                        if (item != null && item.getType() != Material.AIR) {
                            Map<Integer, ItemStack> leftovers = sharedTreasureInventory.addItem(item.clone());
                            leftovers.values().forEach(leftover -> plugin.getLogger().warning(
                                    "Treasure Hunt: could not migrate legacy chest item " + leftover.getType()));
                        }
                    }
                }
            }
            randomizeLootSlots();
        }
        eventRarity = savedState.getString("event-rarity", "common");
        guardianManager.spawn(activeCenter, eventRarity);
        openingDurationMillis = openingDurationForRarity();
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
            updateOpeningBossBar(remaining, openingDurationMillis, "Откроются через");
            if (remaining <= 0L) {
                openingTask.cancel();
                openingTask = null;
                openingCompleted = true;
                expiryAtMillis = 0L;
                scheduleOpenedChestRemoval();
                saveEventState();
                Bukkit.broadcastMessage("§b❄ §aВся группа праздничных сундуков открыта после восстановления события!");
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
