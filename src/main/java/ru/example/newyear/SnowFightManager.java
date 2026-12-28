package ru.example.newyear;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

import java.util.*;

public class SnowFightManager {
    private final NewYearPlugin plugin;
    private BukkitTask startTask;
    private BukkitTask warnTask;
    private BukkitTask endTask;
    private BukkitTask bossbarTask;
    private BukkitTask returnTask;
    private BossBar bossBar;
    private long nextStartMillis = 0;
    private boolean active = false;
    private final File eventStateFile;
    private final YamlConfiguration eventState;
    private long eventEndsAtMillis;
    private long lastStateSaveAt;

    // Очки за попадания
    private final Map<UUID, Integer> hits = new HashMap<>();
    // Точки возврата
    private final Map<UUID, Location> returnLocations = new HashMap<>();
    private final Map<UUID, Scoreboard> previousScoreboards = new HashMap<>();
    private final NamespacedKey returnWorldKey;
    private final NamespacedKey returnXKey;
    private final NamespacedKey returnYKey;
    private final NamespacedKey returnZKey;
    private final NamespacedKey returnYawKey;
    private final NamespacedKey returnPitchKey;

    public SnowFightManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.returnWorldKey = new NamespacedKey(plugin, "snowfight_return_world");
        this.returnXKey = new NamespacedKey(plugin, "snowfight_return_x");
        this.returnYKey = new NamespacedKey(plugin, "snowfight_return_y");
        this.returnZKey = new NamespacedKey(plugin, "snowfight_return_z");
        this.returnYawKey = new NamespacedKey(plugin, "snowfight_return_yaw");
        this.returnPitchKey = new NamespacedKey(plugin, "snowfight_return_pitch");
        this.eventStateFile = new File(plugin.getDataFolder(), "snow-fight-state.yml");
        this.eventState = YamlConfiguration.loadConfiguration(eventStateFile);
    }

    public void start() {
        if (startTask != null) { startTask.cancel(); startTask = null; }
        if (warnTask != null) { warnTask.cancel(); warnTask = null; }
        if (!active) restoreActiveEvent();
        scheduleNextEvent();
    }

    public void startNow() {
        stop();
        announceStart();
        scheduleNextEvent();
    }

    private void scheduleNextEvent() {
        if (!plugin.getConfigManager().getSettings().getBoolean("snow-fight.enabled", true)) {
            nextStartMillis = 0L;
            return;
        }

        int interval = Math.max(1, plugin.getConfigManager().getSettings().getInt("snow-fight.interval-minutes", 30));
        int warn = Math.max(0, Math.min(interval, plugin.getConfigManager().getSettings().getInt("snow-fight.warn-minutes", 5)));
        long intervalTicks = interval * 60L * 20L;
        long warnTicks = (interval - warn) * 60L * 20L;

        nextStartMillis = System.currentTimeMillis() + intervalTicks * 50L;
        startTask = Bukkit.getScheduler().runTaskTimer(plugin, this::announceStart, intervalTicks, intervalTicks);
        if (warn > 0 && warnTicks > 0) {
            warnTask = Bukkit.getScheduler().runTaskTimer(plugin, this::announceWarning, warnTicks, intervalTicks);
        }
    }

    public void stop() {
        if (startTask != null) { startTask.cancel(); startTask = null; }
        if (warnTask != null) { warnTask.cancel(); warnTask = null; }
        if (endTask != null) { endTask.cancel(); endTask = null; }
        if (bossbarTask != null) { bossbarTask.cancel(); bossbarTask = null; }
        if (returnTask != null) { returnTask.cancel(); returnTask = null; }
        if (bossBar != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                p.hideBossBar(bossBar);
            }
            bossBar = null;
        }
        boolean wasActive = active;
        active = false;
        nextStartMillis = 0L;
        eventEndsAtMillis = 0L;
        eventState.set("active", false);
        try { eventState.save(eventStateFile); } catch (IOException ex) {
            plugin.getLogger().warning("Не удалось сохранить состояние снежного боя: " + ex.getMessage());
        }
        if (wasActive || !returnLocations.isEmpty()) returnAll();
        for (Player online : Bukkit.getOnlinePlayers()) restoreScoreboard(online);
    }

    public void shutdown() {
        saveEventState();
        if (startTask != null) { startTask.cancel(); startTask = null; }
        if (warnTask != null) { warnTask.cancel(); warnTask = null; }
        if (endTask != null) { endTask.cancel(); endTask = null; }
        if (bossbarTask != null) { bossbarTask.cancel(); bossbarTask = null; }
        if (returnTask != null) { returnTask.cancel(); returnTask = null; }
        hideBossBarFromEveryone();
        for (Player online : Bukkit.getOnlinePlayers()) restoreScoreboard(online);
    }

    private void saveEventState() {
        eventState.set("active", active);
        eventState.set("ends-at", eventEndsAtMillis);
        eventState.set("hits", null);
        for (Map.Entry<UUID, Integer> entry : hits.entrySet()) {
            eventState.set("hits." + entry.getKey(), entry.getValue());
        }
        try {
            if (!eventStateFile.getParentFile().exists()) eventStateFile.getParentFile().mkdirs();
            eventState.save(eventStateFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить состояние снежного боя: " + ex.getMessage());
        }
    }

    private boolean restoreActiveEvent() {
        if (!eventState.getBoolean("active", false)) return false;
        long remaining = eventState.getLong("ends-at", 0L) - System.currentTimeMillis();
        if (remaining <= 0L) {
            eventState.set("active", false);
            try { eventState.save(eventStateFile); } catch (IOException ignored) { }
            return false;
        }
        active = true;
        eventEndsAtMillis = System.currentTimeMillis() + remaining;
        hits.clear();
        var section = eventState.getConfigurationSection("hits");
        if (section != null) {
            for (String id : section.getKeys(false)) {
                try { hits.put(UUID.fromString(id), section.getInt(id)); }
                catch (IllegalArgumentException ignored) { }
            }
        }
        int totalSeconds = Math.max(1, (int) Math.ceil(remaining / 1000.0));
        bossBar = BossBar.bossBar(
                Component.text("❄ Снежный бой — " + formatTime(totalSeconds)).color(NamedTextColor.AQUA),
                1.0f, BossBar.Color.BLUE, BossBar.Overlay.PROGRESS);
        syncBossBarVisibility();
        updateSidebar();
        final int[] left = {totalSeconds};
        bossbarTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            left[0]--;
            if (!active || bossBar == null || left[0] <= 0) return;
            bossBar.progress(Math.max(0f, left[0] / (float) totalSeconds));
            bossBar.name(Component.text("❄ Снежный бой — " + formatTime(left[0])).color(NamedTextColor.AQUA));
        }, 20L, 20L);
        endTask = Bukkit.getScheduler().runTaskLater(plugin, this::endEvent, Math.max(1L, remaining / 50L));
        Bukkit.broadcastMessage("§b❄ Снежный бой восстановлен после перезапуска сервера!");
        return true;
    }

    private void announceWarning() {
        int warn = plugin.getConfigManager().getSettings().getInt("snow-fight.warn-minutes", 5);
        Bukkit.broadcast(Component.text("❄ Снежный бой начнётся через " + warn + " минут!")
                .color(NamedTextColor.AQUA)
                .decoration(TextDecoration.ITALIC, false));
    }

    private void announceStart() {
        if (active) {
            plugin.getLogger().warning("Пропускаю запуск снежного боя: предыдущий ивент ещё активен.");
            return;
        }
        active = true;
        hits.clear();

        int intervalMinutes = Math.max(1, plugin.getConfigManager().getSettings().getInt("snow-fight.interval-minutes", 30));
        nextStartMillis = System.currentTimeMillis() + intervalMinutes * 60L * 1000L;

        Component click = Component.text("[Клик!]")
                .color(NamedTextColor.GREEN)
                .decorate(TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false)
                .clickEvent(ClickEvent.runCommand("/newyear snow join"));

        Bukkit.broadcast(Component.text("❄ Снежный бой начался! ")
                .color(NamedTextColor.AQUA)
                .append(click)
                .append(Component.text(" — телепорт на арену").color(NamedTextColor.GRAY))
                .decoration(TextDecoration.ITALIC, false));

        int duration = Math.min(1440, Math.max(1,
                plugin.getConfigManager().getSettings().getInt("snow-fight.duration-minutes", 4)));
        int durationSeconds = duration * 60;
        eventEndsAtMillis = System.currentTimeMillis() + durationSeconds * 1000L;
        saveEventState();

        // BossBar таймер
        bossBar = BossBar.bossBar(
                Component.text("❄ Снежный бой — " + formatTime(durationSeconds)).color(NamedTextColor.AQUA),
                1.0f,
                BossBar.Color.BLUE,
                BossBar.Overlay.PROGRESS
        );
        syncBossBarVisibility();
        updateSidebar();

        final int[] remaining = {durationSeconds};
        bossbarTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            remaining[0]--;
            if (remaining[0] <= 0) {
                bossbarTask.cancel();
                return;
            }
            if (bossBar == null || !active) {
                if (bossbarTask != null) {
                    bossbarTask.cancel();
                    bossbarTask = null;
                }
                return;
            }
            bossBar.progress(Math.max(0f, Math.min(1f, remaining[0] / (float) durationSeconds)));
            bossBar.name(Component.text("❄ Снежный бой — " + formatTime(remaining[0]))
                    .color(NamedTextColor.AQUA));
        }, 20L, 20L);

        endTask = Bukkit.getScheduler().runTaskLater(plugin, this::endEvent, durationSeconds * 20L);
    }

    private void endEvent() {
        active = false;
        eventEndsAtMillis = 0L;
        eventState.set("active", false);
        try { eventState.save(eventStateFile); } catch (IOException ex) {
            plugin.getLogger().warning("Не удалось очистить состояние снежного боя: " + ex.getMessage());
        }
        if (bossbarTask != null) {
            bossbarTask.cancel();
            bossbarTask = null;
        }

        // Определяем победителя
        UUID winnerUuid = null;
        int maxHits = 0;
        for (Map.Entry<UUID, Integer> entry : hits.entrySet()) {
            if (entry.getValue() > maxHits) {
                maxHits = entry.getValue();
                winnerUuid = entry.getKey();
            }
        }

        Player winner = winnerUuid != null ? Bukkit.getPlayer(winnerUuid) : null;

        if (winner != null) {
            Bukkit.broadcast(Component.text("🏆 Победитель снежного боя: ")
                    .color(NamedTextColor.GOLD)
                    .append(Component.text(winner.getName() + " (" + maxHits + " попаданий)").color(NamedTextColor.YELLOW))
                    .decoration(TextDecoration.ITALIC, false));

            for (Player p : Bukkit.getOnlinePlayers()) {
                p.showTitle(net.kyori.adventure.title.Title.title(
                        Component.text("🏆 Победитель!").color(NamedTextColor.GOLD),
                        Component.text(winner.getName()).color(NamedTextColor.YELLOW)
                ));
                p.playSound(p.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            }
        } else {
            Bukkit.broadcast(Component.text("❄ Снежный бой закончен! Победителей нет.")
                    .color(NamedTextColor.RED)
                    .decoration(TextDecoration.ITALIC, false));
        }

        // Скрываем bossbar и сразу убираем таблицу: после окончания ивента
        // sidebar не должен оставаться видимым во время задержки возврата.
        hideBossBarFromEveryone();
        updateSidebar();

        // Возврат через 10 секунд
        int delay = Math.max(0, plugin.getConfigManager().getSettings().getInt("snow-fight.return-delay-seconds", 10));
        returnTask = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            returnTask = null;
            returnAll();
        }, delay * 20L);
    }

    private void returnAll() {
        for (Map.Entry<UUID, Location> entry : new ArrayList<>(returnLocations.entrySet())) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) continue;
            Location back = entry.getValue();
            if (!teleportToSavedLocation(player, back)) {
                plugin.getLogger().warning("Не удалось вернуть игрока " + player.getName()
                        + " на сохранённую точку. Повторная попытка будет при следующем входе.");
                continue;
            }
            player.sendMessage("§aВы возвращены на прежнее место.");
            returnLocations.remove(entry.getKey());
            clearSavedReturnLocation(player);
            restoreScoreboard(player);
        }
        hits.clear();
        for (Player online : Bukkit.getOnlinePlayers()) restoreScoreboard(online);
    }

    public void addHit(Player shooter, Player victim) {
        if (!active || shooter == null || victim == null || shooter.equals(victim)) return;
        if (!isInArena(shooter) || !isInArena(victim)) return;
        hits.merge(shooter.getUniqueId(), 1, Integer::sum);
        plugin.getPlayerDataManager().addHit(shooter);
        plugin.getProgressManager().addStat(shooter, "snow_hits", 1);
        if (System.currentTimeMillis() - lastStateSaveAt >= 1000L) {
            saveEventState();
            lastStateSaveAt = System.currentTimeMillis();
        }
        updateSidebar();
    }

    private void restoreScoreboard(Player player) {
        Scoreboard previous = previousScoreboards.remove(player.getUniqueId());
        if (previous != null) player.setScoreboard(previous);
    }

    public int getHits(Player p) {
        return plugin.getPlayerDataManager().getHits(p);
    }

    public void updateSidebar() {
        if (Bukkit.getScoreboardManager() == null) return;
        List<Map.Entry<UUID, Integer>> sorted = new ArrayList<>(hits.entrySet());
        sorted.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));

        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!active || !isInArena(player)) {
                restoreScoreboard(player);
                continue;
            }
            previousScoreboards.putIfAbsent(player.getUniqueId(), player.getScoreboard());
            Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
            Objective objective = board.registerNewObjective("snowfight", "dummy", "❄ Снежный бой");
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);

            objective.getScore("Топ попаданий").setScore(6);
            int line = 5;
            for (int i = 0; i < Math.min(5, sorted.size()); i++) {
                Map.Entry<UUID, Integer> entry = sorted.get(i);
                Player scorer = Bukkit.getPlayer(entry.getKey());
                String name = scorer != null ? scorer.getName() : "Игрок";
                objective.getScore(name + ": " + entry.getValue()).setScore(line--);
            }
            player.setScoreboard(board);
        }
    }

    private String formatTime(int seconds) {
        int m = seconds / 60;
        int s = seconds % 60;
        return String.format("%02d:%02d", m, s);
    }

    public long getDelaySeconds() {
        if (nextStartMillis <= 0) return -1;
        long diff = nextStartMillis - System.currentTimeMillis();
        return Math.max(0, diff / 1000L);
    }

    public Location getEventLocation() {
        String worldName = plugin.getConfigManager().getSettings().getString("snow-fight.world", "arena");
        World world = findWorld(worldName);
        if (world == null) return null;
        if (plugin.getConfigManager().getSettings().contains("snow-fight.spawn.x")) {
            return new Location(world,
                    plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.x", 0),
                    plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.y", 64),
                    plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.z", 0));
        }
        return world.getSpawnLocation().clone();
    }

    public boolean isActive() {
        return active;
    }

    public void handleJoin(Player player) {
        Location back = returnLocations.get(player.getUniqueId());
        if (back == null) {
            back = loadSavedReturnLocation(player);
            if (back != null) returnLocations.put(player.getUniqueId(), back);
        }
        syncBossBarVisibility(player);
        if (active && back != null) {
            joinArena(player);
            return;
        }
        if (!active && back != null) {
            if (teleportToSavedLocation(player, back)) {
                returnLocations.remove(player.getUniqueId());
                clearSavedReturnLocation(player);
                restoreScoreboard(player);
            } else {
                player.sendMessage("§cНе удалось вернуть вас на сохранённое место. Обратитесь к администратору.");
                plugin.getLogger().warning("Не удалось восстановить точку возврата игрока " + player.getName());
            }
        }
        updateSidebar();
    }

    private boolean teleportToSavedLocation(Player player, Location back) {
        if (back != null && back.getWorld() != null && player.teleport(back)) {
            return true;
        }
        for (World world : Bukkit.getWorlds()) {
            if (player.teleport(world.getSpawnLocation())) {
                return true;
            }
        }
        return false;
    }

    private void saveReturnLocation(Player player, Location location) {
        if (location == null || location.getWorld() == null) return;
        var data = player.getPersistentDataContainer();
        data.set(returnWorldKey, PersistentDataType.STRING, location.getWorld().getName());
        data.set(returnXKey, PersistentDataType.DOUBLE, location.getX());
        data.set(returnYKey, PersistentDataType.DOUBLE, location.getY());
        data.set(returnZKey, PersistentDataType.DOUBLE, location.getZ());
        data.set(returnYawKey, PersistentDataType.FLOAT, location.getYaw());
        data.set(returnPitchKey, PersistentDataType.FLOAT, location.getPitch());
    }

    private Location loadSavedReturnLocation(Player player) {
        var data = player.getPersistentDataContainer();
        String worldName = data.get(returnWorldKey, PersistentDataType.STRING);
        if (worldName == null
                || !data.has(returnXKey, PersistentDataType.DOUBLE)
                || !data.has(returnYKey, PersistentDataType.DOUBLE)
                || !data.has(returnZKey, PersistentDataType.DOUBLE)) return null;
        World world = findWorld(worldName);
        if (world == null) {
            return Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0).getSpawnLocation();
        }
        float yaw = data.getOrDefault(returnYawKey, PersistentDataType.FLOAT, 0f);
        float pitch = data.getOrDefault(returnPitchKey, PersistentDataType.FLOAT, 0f);
        return new Location(world,
                data.get(returnXKey, PersistentDataType.DOUBLE),
                data.get(returnYKey, PersistentDataType.DOUBLE),
                data.get(returnZKey, PersistentDataType.DOUBLE), yaw, pitch);
    }

    private void clearSavedReturnLocation(Player player) {
        var data = player.getPersistentDataContainer();
        data.remove(returnWorldKey);
        data.remove(returnXKey);
        data.remove(returnYKey);
        data.remove(returnZKey);
        data.remove(returnYawKey);
        data.remove(returnPitchKey);
    }

    public void handleWorldChange(Player player) {
        syncBossBarVisibility(player);
        updateSidebar();
    }

    private void syncBossBarVisibility() {
        for (Player player : Bukkit.getOnlinePlayers()) syncBossBarVisibility(player);
    }

    private void syncBossBarVisibility(Player player) {
        if (bossBar == null) return;
        if (active) player.showBossBar(bossBar);
        else player.hideBossBar(bossBar);
    }

    private void hideBossBarFromEveryone() {
        if (bossBar == null) return;
        for (Player player : Bukkit.getOnlinePlayers()) player.hideBossBar(bossBar);
        bossBar = null;
    }

    public boolean isInArena(Player p) {
        String worldName = plugin.getConfigManager().getSettings().getString("snow-fight.world", "arena");
        World arena = findWorld(worldName);
        return arena != null && p.getWorld().equals(arena);
    }

    public void joinArena(Player p) {
        String worldName = plugin.getConfigManager().getSettings().getString("snow-fight.world", "arena");
        World world = findWorld(worldName);
        if (world == null) {
            File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
            File levelData = new File(worldFolder, "level.dat");
            if (levelData.isFile()) {
                p.sendMessage("§eМир арены найден на диске. Загружаю...");
                loadExistingArenaWorld(p, worldName);
                return;
            }

            String loaded = Bukkit.getWorlds().stream().map(World::getName)
                    .reduce((a, b) -> a + ", " + b).orElse("нет загруженных миров");
            p.sendMessage("§cМир арены не зарегистрирован в Bukkit: " + worldName);
            plugin.getLogger().warning("Мир арены '" + worldName + "' не найден в Bukkit. Загруженные миры: " + loaded
                    + ". Папка мира не найдена в world container; новый мир автоматически не создаётся.");
            return;
        }
        teleportToArena(p, world);
    }

    private World findWorld(String worldName) {
        if (worldName == null || worldName.isBlank()) return null;

        World world = Bukkit.getWorld(worldName);
        if (world != null) return world;

        // Worlds plugin exposes namespaced worlds: worlds:arena is registered
        // in Bukkit as worlds_arena. Keep the short config name "arena" usable.
        String worldsPluginName = "worlds_" + worldName.replace(':', '_');
        world = Bukkit.getWorld(worldsPluginName);
        if (world != null) return world;

        String normalizedName = worldName.replace(':', '_');
        return Bukkit.getWorlds().stream()
                .filter(candidate -> candidate.getName().equalsIgnoreCase(worldName)
                        || candidate.getName().equalsIgnoreCase(normalizedName)
                        || candidate.getName().equalsIgnoreCase(worldsPluginName))
                .findFirst().orElse(null);
    }

    private void loadExistingArenaWorld(Player player, String worldName) {
        if (!player.isOnline()) return;
        if (Bukkit.isTickingWorlds()) {
            Bukkit.getScheduler().runTaskLater(plugin,
                    () -> loadExistingArenaWorld(player, worldName), 1L);
            return;
        }
        try {
            World world = Bukkit.createWorld(new WorldCreator(worldName));
            if (world == null) {
                player.sendMessage("§cНе удалось загрузить мир арены: " + worldName);
                return;
            }
            teleportToArena(player, world);
        } catch (IllegalStateException ex) {
            Bukkit.getScheduler().runTaskLater(plugin,
                    () -> loadExistingArenaWorld(player, worldName), 1L);
        } catch (Exception ex) {
            plugin.getLogger().severe("Ошибка загрузки мира арены '" + worldName + "': " + ex.getMessage());
            player.sendMessage("§cОшибка загрузки мира арены. Подробности в консоли.");
        }
    }

    private boolean isSafeEventLocation(Location location) {
        if (location == null || location.getWorld() == null) return false;
        if (location.getX() * location.getX() + location.getZ() * location.getZ() > 25_000_000.0) return false;
        return location.getY() >= location.getWorld().getMinHeight()
                && location.getY() < location.getWorld().getMaxHeight() - 1
                && location.getBlock().isPassable()
                && location.clone().add(0, 1, 0).getBlock().isPassable();
    }

    private Location findRandomArenaLocation(World world) {
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 120; attempt++) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double radius = Math.sqrt(random.nextDouble()) * 5000.0;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            Location borderCheck = new Location(world, x, 64, z);
            if (!world.getWorldBorder().isInside(borderCheck)) continue;
            org.bukkit.block.Block ground = world.getHighestBlockAt(x, z);
            Location candidate = ground.getLocation().add(0.5, 1, 0.5);
            if (ground.getType().isSolid() && !ground.isLiquid() && isSafeEventLocation(candidate)) return candidate;
        }
        return null;
    }

    private void teleportToArena(Player player, World world) {
        Location previous = player.getLocation().clone();
        Location target = world.getSpawnLocation().clone();
        if (plugin.getConfigManager().getSettings().contains("snow-fight.spawn.x")) {
            target = new Location(world,
                    plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.x", 0),
                    plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.y", 64),
                    plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.z", 0),
                    (float) plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.yaw", 0),
                    (float) plugin.getConfigManager().getSettings().getDouble("snow-fight.spawn.pitch", 0));
        }

        boolean targetIsSafe = isSafeEventLocation(target);
        if (!targetIsSafe) {
            plugin.getLogger().warning("Точка арены небезопасна или находится дальше 5000 блоков от 0,0; ищу безопасную точку в разрешённом радиусе.");
            target = findRandomArenaLocation(world);
            targetIsSafe = target != null;
        }
        if (!targetIsSafe) {
            player.sendMessage("§cНе удалось найти безопасную точку арены в радиусе 5000 блоков от 0,0.");
            return;
        }

        boolean teleported = player.teleport(target);
        if (!teleported) {
            plugin.getLogger().warning("Не удалось телепортировать " + player.getName()
                    + " на заданную точку арены. Пробую точку появления мира.");
            teleported = player.teleport(world.getSpawnLocation());
        }
        if (!teleported) {
            player.sendMessage("§cНе удалось телепортировать вас на арену. Ваша точка возврата не изменена.");
            return;
        }

        plugin.getProgressManager().addStat(player, "snow_joins", 1);
        returnLocations.putIfAbsent(player.getUniqueId(), previous);
        saveReturnLocation(player, returnLocations.get(player.getUniqueId()));
        syncBossBarVisibility(player);
        updateSidebar();
        player.getInventory().addItem(new ItemStack(Material.SNOWBALL, 1))
                .values().forEach(leftover -> player.getWorld().dropItemNaturally(player.getLocation(), leftover));
        player.sendMessage("§aВы успешно телепортированы на арену снежного боя!");
    }
}
