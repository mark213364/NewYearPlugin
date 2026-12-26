package ru.example.newyear;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public class GrinchManager implements Listener {
    private final NewYearPlugin plugin;
    private final NamespacedKey key;
    private final Map<UUID, Double> damage = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private UUID bossId;
    private BossBar bar;
    private BukkitTask attackTask;
    private BukkitTask autoSpawnTask;
    private int tick;

    public GrinchManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "grinch_boss");
    }

    public void start() {
        if (autoSpawnTask != null) autoSpawnTask.cancel();
        autoSpawnTask = null;
        if (!plugin.getConfigManager().getSettings().getBoolean("grinch.auto-spawn", false)) return;
        if (getNormalWorld() == null) {
            plugin.getLogger().warning("Автоспавн Гринча включён, но обычный мир (NORMAL) не найден.");
            return;
        }
        long intervalMinutes = Math.max(10L, plugin.getConfigManager().getSettings().getLong("grinch.interval-minutes", 360L));
        autoSpawnTask = Bukkit.getScheduler().runTaskTimer(plugin, this::spawnAtConfiguredLocation,
                20L, intervalMinutes * 60L * 20L);
    }

    public boolean isBoss(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public void spawn(Location location) {
        if (bossId != null && Bukkit.getEntity(bossId) != null) {
            Bukkit.broadcastMessage("§cГринч уже находится в мире!");
            return;
        }
        damage.clear();
        names.clear();
        Zombie boss = (Zombie) location.getWorld().spawnEntity(location, EntityType.ZOMBIE);
        boss.setAdult();
        boss.setCustomName("§2§lГРИНЧ §a✦ Похититель праздника");
        boss.setCustomNameVisible(true);
        boss.setRemoveWhenFarAway(false);
        boss.setCanPickupItems(false);
        boss.setPersistent(true);
        boss.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        double maxHealth = Math.max(1.0, plugin.getConfigManager().getSettings().getDouble("grinch.health", 600.0));
        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(maxHealth);
        boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(Math.max(1.0, plugin.getConfigManager().getSettings().getDouble("grinch.attack-damage", 12.0)));
        boss.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.34);
        // Attribute.SCALE enlarges both the rendered entity and its collision box.
        boss.getAttribute(Attribute.SCALE).setBaseValue(Math.max(0.5, plugin.getConfigManager().getSettings().getDouble("grinch.scale", 2.0)));
        boss.setHealth(maxHealth);
        boss.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
        equip(boss);
        bossId = boss.getUniqueId();
        bar = Bukkit.createBossBar("§2§lГРИНЧ §a" + (int) maxHealth + " / " + (int) maxHealth + " HP", BarColor.GREEN, BarStyle.SEGMENTED_10);
        bar.setVisible(true);
        for (Player player : Bukkit.getOnlinePlayers()) {
            player.sendTitle("§2§lГРИНЧ!", "§aОн пришёл испортить праздник!", 10, 70, 20);
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 0.65f);
            bar.addPlayer(player);
        }
        String worldName = boss.getWorld().getName();
        int x = boss.getLocation().getBlockX();
        int y = boss.getLocation().getBlockY();
        int z = boss.getLocation().getBlockZ();
        Bukkit.broadcastMessage("§2§l✦ ГРИНЧ ПОЯВИЛСЯ! §aОтправляйтесь на бой!");
        Bukkit.broadcastMessage("§bКоординаты Гринча: §f" + worldName + " §eX: " + x + " Y: " + y + " Z: " + z);
        long attackInterval = Math.max(10L, plugin.getConfigManager().getSettings().getLong("grinch.attack-interval-ticks", 40L));
        attackTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, attackInterval, attackInterval);
    }

    private void equip(Zombie boss) {
        ItemStack helmet = new ItemStack(Material.CARVED_PUMPKIN);
        ItemStack chest = leather(Material.LEATHER_CHESTPLATE, Color.GREEN);
        ItemStack legs = leather(Material.LEATHER_LEGGINGS, Color.GREEN);
        ItemStack boots = leather(Material.LEATHER_BOOTS, Color.GREEN);
        boss.getEquipment().setHelmet(helmet);
        boss.getEquipment().setChestplate(chest);
        boss.getEquipment().setLeggings(legs);
        boss.getEquipment().setBoots(boots);
        boss.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_AXE));
        boss.getEquipment().setHelmetDropChance(0f);
        boss.getEquipment().setChestplateDropChance(0f);
        boss.getEquipment().setLeggingsDropChance(0f);
        boss.getEquipment().setBootsDropChance(0f);
        boss.getEquipment().setItemInMainHandDropChance(0f);
    }

    private ItemStack leather(Material material, Color color) {
        ItemStack item = new ItemStack(material);
        LeatherArmorMeta meta = (LeatherArmorMeta) item.getItemMeta();
        meta.setColor(color);
        item.setItemMeta(meta);
        return item;
    }

    private void tick() {
        Entity entity = bossId == null ? null : Bukkit.getEntity(bossId);
        if (!(entity instanceof Zombie boss) || boss.isDead()) {
            stopBoss();
            return;
        }
        tick++;
        double max = boss.getAttribute(Attribute.MAX_HEALTH).getValue();
        double hp = Math.max(0, boss.getHealth());
        if (bar != null) {
            bar.setProgress(Math.max(0, Math.min(1, hp / max)));
            bar.setTitle("§2§lГРИНЧ §a" + (int) hp + " / " + (int) max + " HP");
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getWorld().equals(boss.getWorld()) && p.getLocation().distanceSquared(boss.getLocation()) < 1600) {
                    if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
                } else bar.removePlayer(p);
            }
        }
        List<Player> nearby = boss.getWorld().getPlayers().stream()
                .filter(p -> p.getLocation().distanceSquared(boss.getLocation()) <= 20 * 20).toList();
        if (nearby.isEmpty()) return;
        if (tick % 3 == 0) {
            Player target = nearby.get(ThreadLocalRandom.current().nextInt(nearby.size()));
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
            target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 50, 0));
            target.sendMessage("§2Гринч окутал вас ледяным проклятием!");
            boss.getWorld().strikeLightningEffect(target.getLocation());
        } else if (tick % 3 == 1) {
            for (int i = 0; i < 6; i++) {
                Snowball snowball = boss.launchProjectile(Snowball.class);
                snowball.setVelocity(new Vector(
                        ThreadLocalRandom.current().nextDouble(-0.45, 0.45),
                        0.35,
                        ThreadLocalRandom.current().nextDouble(-0.45, 0.45)));
            }
        } else {
            for (int i = 0; i < 2; i++) {
                Silverfish minion = boss.getWorld().spawn(boss.getLocation().add(
                        ThreadLocalRandom.current().nextDouble(-2, 2), 0,
                        ThreadLocalRandom.current().nextDouble(-2, 2)), Silverfish.class);
                minion.setCustomName("§aПриспешник Гринча");
                minion.setCustomNameVisible(true);
                minion.setTarget(nearby.get(ThreadLocalRandom.current().nextInt(nearby.size())));
                Bukkit.getScheduler().runTaskLater(plugin, minion::remove, 20L * 30);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBossDamage(EntityDamageByEntityEvent event) {
        if (!isBoss(event.getEntity())) return;
        Player player = getPlayer(event.getDamager());
        if (player == null) return;
        damage.merge(player.getUniqueId(), event.getFinalDamage(), Double::sum);
        names.put(player.getUniqueId(), player.getName());
    }

    private Player getPlayer(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
        return null;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDeath(EntityDeathEvent event) {
        if (!isBoss(event.getEntity())) return;
        event.getDrops().clear();
        event.setDroppedExp(0);
        double total = damage.values().stream().mapToDouble(Double::doubleValue).sum();
        List<Map.Entry<UUID, Double>> ranked = damage.entrySet().stream()
                .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed()).toList();
        UUID goldenWinner = !ranked.isEmpty() && ThreadLocalRandom.current().nextDouble() < Math.max(0.0, Math.min(1.0, plugin.getConfigManager().getSettings().getDouble("grinch.golden-gift-chance", 0.01)))
                ? ranked.get(0).getKey() : null;
        int rank = 0;
        for (Map.Entry<UUID, Double> entry : ranked) {
            rank++;
            UUID uuid = entry.getKey();
            String playerName = names.getOrDefault(uuid, plugin.getProgressManager().getName(uuid));
            Player player = Bukkit.getPlayer(uuid);
            double share = total <= 0 ? 0 : entry.getValue() / total;
            var rewards = plugin.getConfigManager().getSettings();
            String rewardPath = "grinch.rewards.";
            int emeralds = Math.max(rewards.getInt(rewardPath + "emerald-min", 2),
                    Math.min(rewards.getInt(rewardPath + "emerald-max", 32),
                            (int) Math.ceil(rewards.getDouble(rewardPath + "emerald-base", 8)
                                    + share * rewards.getDouble(rewardPath + "emerald-percentage", 40))));
            int bottles = Math.max(1, Math.min(rewards.getInt(rewardPath + "experience-max", 16),
                    rewards.getInt(rewardPath + "experience-base", 2)
                            + (int) (share * rewards.getDouble(rewardPath + "experience-percentage", 14))));
            int diamonds = rank == 1 ? Math.max(0, rewards.getInt(rewardPath + "first-place-diamonds", 3)) : 0;
            boolean goldenGift = uuid.equals(goldenWinner);
            plugin.getProgressManager().addStat(uuid, playerName, "grinch_kills", 1);
            if (player != null && player.isOnline()) {
                give(player, new ItemStack(Material.EMERALD, emeralds));
                give(player, new ItemStack(Material.EXPERIENCE_BOTTLE, bottles));
                if (diamonds > 0) give(player, new ItemStack(Material.DIAMOND, diamonds));
                player.sendMessage("§aНаграда за участие: §e" + emeralds + " изумрудов §7(вклад " + (int)(share * 100) + "%)");
                if (rank <= 3) player.sendMessage("§6Вы заняли §e" + rank + " §6место по урону Гринчу!");
                if (goldenGift) {
                    give(player, plugin.getGoldenGiftManager().createGift());
                    player.sendMessage("§6✦ Вам выпал редчайший §eЗОЛОТОЙ ПОДАРОК§6!");
                }
            } else {
                plugin.getProgressManager().addPendingReward(uuid, playerName, emeralds, bottles, diamonds, goldenGift);
            }
        }
        Bukkit.broadcastMessage("§2Гринч повержен! §aСпасибо всем участникам битвы!");
        if (goldenWinner != null) {
            Bukkit.broadcastMessage("§6✦ §eГринч оставил один золотой подарок! Его получил лучший боец."); 
        }
        stopBoss();
    }

    private void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        leftovers.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }

    public void stopBoss() {
        Entity active = bossId == null ? null : Bukkit.getEntity(bossId);
        if (active != null && !active.isDead()) active.remove();
        if (attackTask != null) attackTask.cancel();
        attackTask = null;
        if (bar != null) bar.removeAll();
        bar = null;
        bossId = null;
        damage.clear();
        names.clear();
        tick = 0;
    }

    public void stop() {
        if (autoSpawnTask != null) autoSpawnTask.cancel();
        autoSpawnTask = null;
        stopBoss();
    }

    private Location findRandomSpawnLocation(World world) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int attempt = 0; attempt < 120; attempt++) {
            double angle = random.nextDouble(0, Math.PI * 2);
            double maxRadius = Math.max(1.0, Math.min(5000.0, plugin.getConfigManager().getSettings().getDouble("grinch.spawn-radius", 5000.0)));
            double radius = Math.sqrt(random.nextDouble()) * maxRadius;
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            if (!world.getWorldBorder().isInside(new Location(world, x, 64, z))) continue;
            org.bukkit.block.Block ground = world.getHighestBlockAt(x, z);
            Location candidate = ground.getLocation().add(0.5, 1, 0.5);
            if (!ground.getType().isSolid() || ground.isLiquid()
                    || !candidate.getBlock().isPassable()
                    || !candidate.clone().add(0, 1, 0).getBlock().isPassable()) continue;
            return candidate;
        }
        Location spawn = world.getSpawnLocation().clone();
        if (spawn.getX() * spawn.getX() + spawn.getZ() * spawn.getZ() <= 25_000_000.0
                && spawn.getBlock().isPassable()
                && spawn.clone().add(0, 1, 0).getBlock().isPassable()) return spawn;
        return null;
    }

    private World getNormalWorld() {
        String configured = plugin.getConfigManager().getSettings().getString("grinch.world", "world");
        if (configured != null && !configured.isBlank()) {
            World preferred = Bukkit.getWorld(configured);
            if (preferred != null && preferred.getEnvironment() == World.Environment.NORMAL) return preferred;
        }
        return Bukkit.getWorlds().stream()
                .filter(world -> world.getEnvironment() == World.Environment.NORMAL)
                .findFirst()
                .orElse(null);
    }

    public void spawnAtConfiguredLocation() {
        World world = getNormalWorld();
        if (world == null) {
            Bukkit.broadcastMessage("§cОбычный мир не найден или не загружен. Гринч пока не может появиться.");
            return;
        }
        Location location = findRandomSpawnLocation(world);
        if (location == null) {
            plugin.getLogger().warning("Не удалось найти безопасную точку для Гринча в радиусе 5000 блоков от 0,0.");
            Bukkit.broadcastMessage("§cНе удалось найти безопасное место для появления Гринча.");
            return;
        }
        spawn(location);
    }
}