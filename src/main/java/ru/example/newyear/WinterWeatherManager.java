package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.List;

public class WinterWeatherManager {
    private final NewYearPlugin plugin;
    private BukkitTask task;
    private BukkitTask snowfallTask;

    public WinterWeatherManager(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    public void start() {
        stop();
        var settings = plugin.getConfigManager().getSettings();
        if (!settings.getBoolean("winter.enabled", true)) return;

        long interval = Math.max(20L, settings.getLong("winter.update-interval-ticks", 200L));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::updateWinter, 1L, interval);
        snowfallTask = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnSnowfall, 1L, 10L);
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

        int snowRadius = Math.max(1, Math.min(12, settings.getInt("winter.snow.radius", 4)));
        boolean snowEnabled = settings.getBoolean("winter.snow.enabled", true);
        boolean iceEnabled = settings.getBoolean("winter.ice.enabled", true);
        int iceRadius = Math.max(1, Math.min(12, settings.getInt("winter.ice.radius", 4)));

        for (Player player : Bukkit.getOnlinePlayers()) {
            World world = player.getWorld();
            if (!isWinterWorld(world)) continue;

            if (snowEnabled) {
                addSnowCover(world, player.getLocation().getBlockX(),
                        player.getLocation().getBlockZ(), snowRadius);
            }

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

        for (Player player : Bukkit.getOnlinePlayers()) {
            World world = player.getWorld();
            if (!isWinterWorld(world)) continue;
            world.spawnParticle(Particle.SNOWFLAKE, player.getLocation().add(0, 3, 0),
                    8, 4.0, 2.0, 4.0, 0.01);
        }
    }

    private void addSnowCover(World world, int centerX, int centerZ, int radius) {
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                if ((x - centerX) * (x - centerX) + (z - centerZ) * (z - centerZ) > radius * radius) continue;
                if (!world.isChunkLoaded(x >> 4, z >> 4)) continue;

                Block ground = world.getHighestBlockAt(x, z, HeightMap.MOTION_BLOCKING);
                Block above = ground.getRelative(0, 1, 0);
                if (!ground.getType().isSolid() || !above.isEmpty()) continue;
                if (ground.getType() == Material.ICE || ground.getType() == Material.PACKED_ICE
                        || ground.getType() == Material.BLUE_ICE) continue;
                above.setType(Material.SNOW, false);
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
