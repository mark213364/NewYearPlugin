package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;

public class WinterWeatherManager {
    private final NewYearPlugin plugin;
    private BukkitTask task;
    private BukkitTask snowfallTask;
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
        snowfallChunks.clear();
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
        // Keep winter weather active without modifying blocks on the ground.
        updateWeather();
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
