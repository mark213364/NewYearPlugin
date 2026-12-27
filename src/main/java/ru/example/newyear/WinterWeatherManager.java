package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Snow;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;

public class WinterWeatherManager {
    private final NewYearPlugin plugin;
    private BukkitTask task;
    private BukkitTask snowfallTask;
    private BukkitTask snowCoverTask;
    private final Queue<Chunk> snowChunks = new ArrayDeque<>();
    private final Queue<Chunk> snowfallChunks = new ArrayDeque<>();

    public WinterWeatherManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        var settings = plugin.getConfigManager().getSettings();
        if (!settings.getBoolean("winter.enabled", true)) return;

        long interval = Math.max(20L, settings.getLong("winter.update-interval-ticks", 200L));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateWinter, 1L, interval);
        snowfallTask = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnSnowfall, 1L, 5L);
        snowChunks.clear();
        snowfallChunks.clear();
        snowCoverTask = Bukkit.getScheduler().runTaskTimer(plugin, this::processSnowCover, 1L, 1L);
        updateWeather();
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (snowfallTask != null) {
            snowfallTask.cancel();
            snowfallTask = null;
        }
        if (snowCoverTask != null) {
            snowCoverTask.cancel();
            snowCoverTask = null;
        }
        snowChunks.clear();
        snowfallChunks.clear();
    }

    private List<String> getWorldNames() {
        return plugin.getConfigManager().getSettings().getStringList("winter.worlds");
    }

    private boolean isWinterWorld(World world) {
        List<String> names = getWorldNames();
        return names.isEmpty() || names.stream().anyMatch(name -> name.equalsIgnoreCase(world.getName()));
    }

    private void updateWinter() {
        updateWeather();
        var settings = plugin.getConfigManager().getSettings();

        boolean snowEnabled = settings.getBoolean("winter.snow.enabled", true);
        boolean iceEnabled = settings.getBoolean("winter.ice.enabled", true);
        int iceRadius = Math.max(1, Math.min(12, settings.getInt("winter.ice.radius", 4)));

        for (Player player : Bukkit.getOnlinePlayers()) {
            World world = player.getWorld();
            if (!isWinterWorld(world)) continue;

            if (!iceEnabled) continue;
            int centerX = player.getLocation().getBlockX();
            int centerY = player.getLocation().getBlockY();
            int centerZ = player.getLocation().getBlockZ();

            for (int x = centerX - iceRadius; x <= centerX + iceRadius; x++) {
                for (int z = centerZ - iceRadius; z <= centerZ + iceRadius; z++) {
                    if ((x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ) > iceRadius * iceRadius) continue;
                    if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;
                    for (int y = Math.max(world.getMinHeight(), centerY - 3);
                         y <= Math.min(world.getMaxHeight() - 2, centerY + 3); y++) {
                        Block block = world.getBlockAt(x, y, z);
                        if (block.getType() != Material.WATER || block.getBlockPower() > 0) continue;
                        if (world.getHighestBlockYAt(x, z) != y) continue;
                        if (!block.getRelative(0, 1, 0).isPassable()) continue;
                        block.setType(Material.ICE, false);
                    }
                }
            }
        }
    }

    private void spawnSnowfall() {
        var settings = plugin.getConfigManager().getSettings();
        if (!settings.getBoolean("winter.enabled", true)
                || !settings.getBoolean("winter.snow.enabled", true)) return;

        // Emit snowfall throughout all loaded chunks of every configured winter world.
        // Work in batches every 5 ticks (0.25 s) to avoid a single huge server tick.
        if (snowfallChunks.isEmpty()) {
            for (World world : Bukkit.getWorlds()) {
                if (!isWinterWorld(world)) continue;
                for (Chunk chunk : world.getLoadedChunks()) {
                    snowfallChunks.add(chunk);
                }
            }
        }

        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 16; i++) {
            Chunk chunk = snowfallChunks.poll();
            if (chunk == null) break;
            if (!chunk.isLoaded()) continue;

            World world = chunk.getWorld();
            int baseX = chunk.getX() << 4;
            int baseZ = chunk.getZ() << 4;
            for (int p = 0; p < 4; p++) {
                int x = baseX + random.nextInt(16);
                int z = baseZ + random.nextInt(16);
                int groundY = world.getHighestBlockYAt(x, z);
                double y = Math.min(world.getMaxHeight() - 2,
                        groundY + 10 + random.nextDouble(0, 12));
                world.spawnParticle(Particle.SNOWFLAKE, x + 0.5, y, z + 0.5,
                        5, 1.5, 4.0, 1.5, 0.01);
            }
        }
    }

    /**
     * Spread snow over every currently loaded chunk in configured winter worlds.
     * One chunk is processed per tick to avoid a large synchronous world scan.
     */
    private void processSnowCover() {
        var settings = plugin.getConfigManager().getSettings();
        if (!settings.getBoolean("winter.enabled", true)
                || !settings.getBoolean("winter.snow.enabled", true)) return;

        if (snowChunks.isEmpty()) {
            for (World world : Bukkit.getWorlds()) {
                if (!isWinterWorld(world)) continue;
                for (Chunk chunk : world.getLoadedChunks()) {
                    snowChunks.add(chunk);
                }
            }
        }

        Chunk chunk = snowChunks.poll();
        if (chunk == null || !chunk.isLoaded()) return;
        World world = chunk.getWorld();
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                Block ground = world.getHighestBlockAt(baseX + dx, baseZ + dz, HeightMap.MOTION_BLOCKING);
                if (!ground.getType().isSolid()) continue;
                if (ground.getType() == Material.ICE || ground.getType() == Material.PACKED_ICE
                        || ground.getType() == Material.BLUE_ICE) continue;

                Block snowBlock = ground.getRelative(0, 1, 0);
                if (snowBlock.getType() == Material.SNOW) {
                    Snow snowData = (Snow) snowBlock.getBlockData();
                    if (snowData.getLayers() < 8) {
                        snowData.setLayers(snowData.getLayers() + 1);
                        snowBlock.setBlockData(snowData, false);
                    } else {
                        Block nextLayer = snowBlock.getRelative(0, 1, 0);
                        if (nextLayer.isEmpty()) {
                            nextLayer.setType(Material.SNOW, false);
                        }
                    }
                } else if (snowBlock.isEmpty()) {
                    snowBlock.setType(Material.SNOW, false);
                }
            }
        }
    }

    private void updateWeather() {
        for (World world : Bukkit.getWorlds()) {
            if (!isWinterWorld(world)) continue;
            world.setStorm(true);
            world.setThundering(false);
            world.setWeatherDuration(Integer.MAX_VALUE);
            world.setThunderDuration(Integer.MAX_VALUE);
        }
    }
}
