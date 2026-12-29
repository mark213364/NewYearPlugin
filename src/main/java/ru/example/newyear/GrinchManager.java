package ru.example.newyear;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

public class GrinchManager implements Listener {
    private final NewYearPlugin plugin;
    private final NamespacedKey key;
    private final NamespacedKey rarityKey;
    private String eventRarity = "common";
    private double eventDamageMultiplier = 1.0;
    // Scales incoming damage when the requested health exceeds Minecraft's 1024 HP attribute cap.
    private double eventDamageTakenMultiplier = 1.0;
    private final Map<UUID, Double> damage = new HashMap<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Set<UUID> minionIds = new HashSet<>();
    private UUID bossId;
    private BossBar bar;
    private BukkitTask attackTask;
    private BukkitTask autoSpawnTask;
    private int tick;
    private final File stateFile;
    private final YamlConfiguration state;
    private long lastStateSaveAt;
    private long nextSpawnAtMillis;

    public GrinchManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "grinch_boss");
        this.rarityKey = new NamespacedKey(plugin, "grinch_rarity");
        this.stateFile = new File(plugin.getDataFolder(), "grinch-state.yml");
        this.state = YamlConfiguration.loadConfiguration(stateFile);
    }

    public void start() {
        if (autoSpawnTask != null) autoSpawnTask.cancel();
        restoreExistingBoss();
        autoSpawnTask = null;
        nextSpawnAtMillis = 0L;
        if (!plugin.getConfigManager().getSettings().getBoolean("grinch.auto-spawn", false)) return;
        if (getNormalWorld() == null) {
            plugin.getLogger().warning("Автоспавн Гринча включён, но обычный мир (NORMAL) не найден.");
            return;
        }
        long intervalMinutes = Math.max(10L, plugin.getConfigManager().getSettings().getLong("grinch.interval-minutes", 360L));
        long intervalTicks = intervalMinutes * 60L * 20L;
        nextSpawnAtMillis = System.currentTimeMillis() + 1000L;
        autoSpawnTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            nextSpawnAtMillis = System.currentTimeMillis() + intervalTicks * 50L;
            spawnAtConfiguredLocation();
        }, 20L, intervalTicks);
    }

    public long getDelaySeconds() {
        return nextSpawnAtMillis <= 0L ? -1L : Math.max(0L, (nextSpawnAtMillis - System.currentTimeMillis()) / 1000L);
    }

    public Location getActiveBossLocation() {
        Entity boss = bossId == null ? null : Bukkit.getEntity(bossId);
        return boss == null || boss.isDead() ? null : boss.getLocation().clone();
    }

    public boolean isBoss(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    public boolean isMinion(Entity entity) {
        return entity != null && minionIds.contains(entity.getUniqueId());
    }

    public void spawn(Location location) {
        spawn(location, null);
    }

    public void spawn(Location location, String forcedRarity) {
        if (bossId != null && Bukkit.getEntity(bossId) != null) {
            Bukkit.broadcastMessage("§cГринч уже находится в мире!");
            return;
        }
        damage.clear();
        names.clear();
        eventRarity = normalizeRarity(forcedRarity);
        if (eventRarity == null) {
            Bukkit.broadcastMessage("§cНеизвестная редкость Гринча. Используйте common, uncommon, rare, epic или legendary.");
            return;
        }
        var raritySettings = plugin.getConfigManager().getSettings();
        String rarityPath = "grinch.rarities." + eventRarity;
        eventDamageMultiplier = Math.max(0.1, raritySettings.getDouble(rarityPath + ".damage-multiplier", 1.0));
        Zombie boss = (Zombie) location.getWorld().spawnEntity(location, EntityType.ZOMBIE);
        boss.setAdult();
        String rarityNameForEntity = raritySettings.getString(rarityPath + ".name", "Обычная");
        String rarityColorForEntity = raritySettings.getString(rarityPath + ".color", "§7");
        boss.setCustomName("§2§lГРИНЧ §a✦ §8[" + rarityColorForEntity + rarityNameForEntity + "§8] §aПохититель праздника");
        boss.setCustomNameVisible(true);
        boss.setRemoveWhenFarAway(false);
        boss.setCanPickupItems(false);
        boss.setPersistent(true);
        boss.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        boss.getPersistentDataContainer().set(rarityKey, PersistentDataType.STRING, eventRarity);
        double requestedMaxHealth = Math.max(1.0, raritySettings.getDouble("grinch.health", 600.0)
                * Math.max(0.1, raritySettings.getDouble(rarityPath + ".health-multiplier", 1.0)));
        double maxHealth = Math.min(1024.0, requestedMaxHealth);
        eventDamageTakenMultiplier = maxHealth / requestedMaxHealth;
        boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(maxHealth);
        boss.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(Math.max(1.0,
                raritySettings.getDouble("grinch.attack-damage", 12.0) * eventDamageMultiplier));
        boss.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.34);
        // Attribute.SCALE enlarges both the rendered entity and its collision box.
        boss.getAttribute(Attribute.SCALE).setBaseValue(Math.max(0.5, plugin.getConfigManager().getSettings().getDouble("grinch.scale", 2.0)));
        boss.setHealth(maxHealth);
        boss.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
        equip(boss);

        bossId = boss.getUniqueId();
        saveBossState(boss);
        String rarityDisplay = raritySettings.getString(rarityPath + ".name", "Обычная");
        String rarityColor = raritySettings.getString(rarityPath + ".color", "§7");
        double displayedMaxHealth = maxHealth / eventDamageTakenMultiplier;
        bar = Bukkit.createBossBar("§2§lГРИНЧ §8[" + rarityColor + rarityDisplay + "§8] §a" + (int) displayedMaxHealth + " / " + (int) displayedMaxHealth + " HP", BarColor.GREEN, BarStyle.SEGMENTED_10);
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
        Bukkit.broadcastMessage("§fРедкость ивента: " + rarityColor + "§l" + rarityDisplay
                + " §8| §fЗдоровье: §c" + (int) displayedMaxHealth + " HP §8| §fУрон: §c"
                + String.format(Locale.ROOT, "%.1f", raritySettings.getDouble("grinch.attack-damage", 12.0) * eventDamageMultiplier));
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
        ItemStack weapon = new ItemStack(Material.NETHERITE_AXE);
        weapon.addUnsafeEnchantment(Enchantment.SHARPNESS, 5);
        weapon.addUnsafeEnchantment(Enchantment.KNOCKBACK, 2);
        weapon.addUnsafeEnchantment(Enchantment.FIRE_ASPECT, 2);
        boss.getEquipment().setItemInMainHand(weapon);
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

    private void summonMinions(Zombie boss, List<Player> targets) {
        World world = boss.getWorld();
        Player target = targets.get(ThreadLocalRandom.current().nextInt(targets.size()));
        for (int i = 0; i < 2; i++) {
            Location at = boss.getLocation().clone().add(
                    ThreadLocalRandom.current().nextDouble(-2.5, 2.5), 0,
                    ThreadLocalRandom.current().nextDouble(-2.5, 2.5));
            Zombie guard = world.spawn(at, Zombie.class);
            guard.setAdult();
            guard.setCustomName("§aЛедяной страж Гринча");
            guard.setCustomNameVisible(true);
            guard.setCanPickupItems(false);
            guard.getAttribute(Attribute.MAX_HEALTH).setBaseValue(32.0);
            guard.setHealth(32.0);
            guard.getAttribute(Attribute.ATTACK_DAMAGE).setBaseValue(7.0 * eventDamageMultiplier);
            guard.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.29);
            guard.getEquipment().setHelmet(new ItemStack(Material.IRON_HELMET));
            guard.getEquipment().setChestplate(new ItemStack(Material.IRON_CHESTPLATE));
            guard.getEquipment().setLeggings(new ItemStack(Material.IRON_LEGGINGS));
            guard.getEquipment().setBoots(new ItemStack(Material.IRON_BOOTS));
            guard.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
            guard.getEquipment().setHelmetDropChance(0f);
            guard.getEquipment().setChestplateDropChance(0f);
            guard.getEquipment().setLeggingsDropChance(0f);
            guard.getEquipment().setBootsDropChance(0f);
            guard.getEquipment().setItemInMainHandDropChance(0f);
            guard.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 20 * 45, 0));
            guard.setTarget(target);
            minionIds.add(guard.getUniqueId());
            Bukkit.getScheduler().runTaskLater(plugin, () -> { minionIds.remove(guard.getUniqueId()); if (!guard.isDead()) guard.remove(); }, 20L * 45);
        }
        Skeleton archer = world.spawn(boss.getLocation().clone().add(1, 0, 1), Skeleton.class);
        archer.setCustomName("§bСнежный лучник Гринча");
        archer.setCustomNameVisible(true);
        archer.setCanPickupItems(false);
        archer.getAttribute(Attribute.MAX_HEALTH).setBaseValue(24.0);
        archer.setHealth(24.0);
        archer.getAttribute(Attribute.MOVEMENT_SPEED).setBaseValue(0.25);
        archer.getEquipment().setHelmet(new ItemStack(Material.CHAINMAIL_HELMET));
        archer.getEquipment().setItemInMainHand(new ItemStack(Material.BOW));
        archer.getEquipment().setHelmetDropChance(0f);
        archer.getEquipment().setItemInMainHandDropChance(0f);
        archer.setTarget(target);
        minionIds.add(archer.getUniqueId());
        Bukkit.getScheduler().runTaskLater(plugin, () -> { minionIds.remove(archer.getUniqueId()); if (!archer.isDead()) archer.remove(); }, 20L * 45);
        world.playSound(boss.getLocation(), Sound.ENTITY_ZOMBIE_VILLAGER_CURE, 1.5f, 0.7f);
        world.spawnParticle(Particle.SNOWFLAKE, boss.getLocation().add(0, 1, 0), 60, 2, 1, 2, 0.08);
    }

    private void tick() {
        Entity entity = bossId == null ? null : Bukkit.getEntity(bossId);
        if (!(entity instanceof Zombie boss) || boss.isDead()) {
            stopBoss();
            return;
        }
        tick++;
        removeMinions();
        double max = boss.getAttribute(Attribute.MAX_HEALTH).getValue();
        double hp = Math.max(0, boss.getHealth());
        if (bar != null) {
            bar.setProgress(Math.max(0, Math.min(1, hp / max)));
            String rarityName = plugin.getConfigManager().getSettings().getString("grinch.rarities." + eventRarity + ".name", "Обычная");
            String rarityColor = plugin.getConfigManager().getSettings().getString("grinch.rarities." + eventRarity + ".color", "§7");
            bar.setTitle("§2§lГРИНЧ §8[" + rarityColor + rarityName + "§8] §a" + (int) (hp / eventDamageTakenMultiplier) + " / " + (int) (max / eventDamageTakenMultiplier) + " HP");
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getWorld().equals(boss.getWorld()) && p.getLocation().distanceSquared(boss.getLocation()) < 1600) {
                    if (!bar.getPlayers().contains(p)) bar.addPlayer(p);
                } else bar.removePlayer(p);
            }
        }
        List<Player> nearby = boss.getWorld().getPlayers().stream()
                .filter(p -> p.getLocation().distanceSquared(boss.getLocation()) <= 20 * 20).toList();
        if (nearby.isEmpty()) return;
        int attack = tick % 5;
        Player target = nearby.get(ThreadLocalRandom.current().nextInt(nearby.size()));
        if (attack == 0) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 2));
            target.addPotionEffect(new PotionEffect(PotionEffectType.DARKNESS, 70, 0));
            target.sendMessage("§b❄ Гринч наложил на вас ледяное проклятие!");
            boss.getWorld().strikeLightningEffect(target.getLocation());
            target.getWorld().spawnParticle(Particle.SNOWFLAKE, target.getLocation().add(0, 1, 0), 45, 1, 1, 1, 0.04);
        } else if (attack == 1) {
            Location origin = boss.getEyeLocation();
            Vector direction = target.getEyeLocation().toVector().subtract(origin.toVector()).normalize();
            for (int i = -2; i <= 2; i++) {
                Snowball snowball = boss.launchProjectile(Snowball.class);
                Vector spread = direction.clone().add(new Vector(i * 0.10, 0, i * 0.035)).normalize();
                snowball.setVelocity(spread.multiply(1.35));
            }
            boss.getWorld().playSound(boss.getLocation(), Sound.ENTITY_SNOW_GOLEM_SHOOT, 2f, 0.6f);
        } else if (attack == 2) {
            summonMinions(boss, nearby);
        } else if (attack == 3) {
            Location center = boss.getLocation();
            boss.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 2f, 0.65f);
            boss.getWorld().spawnParticle(Particle.SNOWFLAKE, center, 100, 3, 0.5, 3, 0.08);
            for (Player player : nearby) {
                if (player.getLocation().distanceSquared(center) <= 64) {
                    player.damage(6.0 * eventDamageMultiplier, boss);
                    Vector knockback = player.getLocation().toVector().subtract(center.toVector()).normalize().multiply(1.4);
                    knockback.setY(0.55);
                    player.setVelocity(knockback);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 1));
                }
            }
        } else {
            for (int i = 0; i < 3; i++) {
                Snowball snowball = boss.launchProjectile(Snowball.class);
                Vector aim = target.getEyeLocation().toVector().subtract(boss.getEyeLocation().toVector()).normalize();
                snowball.setVelocity(aim.rotateAroundY((i - 1) * 0.22).multiply(1.15));
            }
            boss.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 60, 1, false, false));
            boss.getWorld().spawnParticle(Particle.SNOWFLAKE, boss.getLocation().add(0, 1, 0), 35, 1, 1, 1, 0.06);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBossDamageReduction(EntityDamageEvent event) {
        if (!isBoss(event.getEntity())) return;
        event.setDamage(event.getDamage() * eventDamageTakenMultiplier);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBossDamage(EntityDamageByEntityEvent event) {
        if (!isBoss(event.getEntity())) return;
        Player player = getPlayer(event.getDamager());
        if (player == null) return;
        damage.merge(player.getUniqueId(), event.getFinalDamage(), Double::sum);
        names.put(player.getUniqueId(), player.getName());
        if (System.currentTimeMillis() - lastStateSaveAt >= 1000L) {
            saveBossState(event.getEntity() instanceof Zombie zombie ? zombie : null);
            lastStateSaveAt = System.currentTimeMillis();
        }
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
        String defeatedRarity = event.getEntity().getPersistentDataContainer()
                .getOrDefault(rarityKey, PersistentDataType.STRING, eventRarity);
        boolean rareOrHigher = List.of("rare", "epic", "legendary").contains(defeatedRarity);
        UUID goldenWinner = rareOrHigher && !ranked.isEmpty()
                && ThreadLocalRandom.current().nextDouble() < Math.max(0.0, Math.min(1.0,
                        plugin.getConfigManager().getSettings().getDouble("grinch.golden-gift-chance", 0.05)))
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
            int emeraldMin = Math.max(1, Math.min(64, rewards.getInt(rewardPath + "emerald-min", 2)));
            int emeraldMax = Math.max(emeraldMin, Math.min(64,
                    rewards.getInt(rewardPath + "emerald-max", 12)));
            int emeralds = Math.max(emeraldMin,
                    Math.min(emeraldMax,
                            (int) Math.ceil(rewards.getDouble(rewardPath + "emerald-base", 2)
                                    + share * rewards.getDouble(rewardPath + "emerald-percentage", 10))));
            int bottles = Math.max(1, Math.min(rewards.getInt(rewardPath + "experience-max", 16),
                    rewards.getInt(rewardPath + "experience-base", 2)
                            + (int) (share * rewards.getDouble(rewardPath + "experience-percentage", 14))));
            int diamonds = rank == 1 ? Math.max(0, rewards.getInt(rewardPath + "first-place-diamonds", 3)) : 0;
            boolean goldenGift = uuid.equals(goldenWinner);
            plugin.getProgressManager().addStat(uuid, playerName, "grinch_kills", 1);
            long snowcoins = plugin.getSnowCoinManager().reward("bosses.grinch");
            if (snowcoins > 0 && plugin.getSnowCoinManager().deposit(uuid, snowcoins, "участие в победе над Гринчем")) {
                if (player != null && player.isOnline()) player.sendMessage("§b+" + String.format(Locale.ROOT, "%,d", snowcoins) + " ❄ Снегокоинов §7(победа над Гринчем)");
            }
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
        Location lootLocation = event.getEntity().getLocation().clone();
        Bukkit.getScheduler().runTask(plugin, () -> dropGrinchLoot(lootLocation, defeatedRarity));
        Bukkit.broadcastMessage("§2Гринч повержен! §aСпасибо всем участникам битвы!");
        if (goldenWinner != null) {
            Bukkit.broadcastMessage("§6✦ §eГринч оставил один золотой подарок! Его получил лучший боец."); 
        }
        stopBoss();
    }

    private void dropGrinchLoot(Location location, String rarity) {
        var settings = plugin.getConfigManager().getSettings();
        String rarityPath = "grinch.rarities." + rarity;
        int min = Math.max(1, settings.getInt(rarityPath + ".loot-rolls-min", settings.getInt("grinch.drop-rolls-min", 1)));
        int max = Math.max(min, settings.getInt(rarityPath + ".loot-rolls-max", settings.getInt("grinch.drop-rolls-max", 3)));
        int rolls = ThreadLocalRandom.current().nextInt(min, max + 1);

        // Та же схема пулов, что и в охоте за подарками:
        // каждый уровень включает указанные нижние пулы.
        List<String> allowedPools = switch (rarity.toLowerCase(Locale.ROOT)) {
            case "common" -> List.of("common");
            case "uncommon" -> List.of("uncommon", "common");
            case "rare" -> List.of("rare", "uncommon");
            case "epic" -> List.of("epic", "rare");
            case "legendary" -> List.of("legendary", "epic", "rare");
            default -> List.of("common");
        };

        List<String> entries = new ArrayList<>();
        int totalWeight = 0;
        for (String tier : allowedPools) {
            String tierPath = "grinch.drops." + tier;
            var tierSection = settings.getConfigurationSection(tierPath + ".items");
            // Backward compatibility: older settings.yml versions stored one material directly under the tier.
            if (tierSection == null && settings.contains(tierPath + ".material")) {
                Material legacyMaterial = Material.matchMaterial(settings.getString(tierPath + ".material", ""));
                if (legacyMaterial != null && !legacyMaterial.isAir()) {
                    entries.add(tierPath);
                    totalWeight += Math.max(1, settings.getInt(tierPath + ".weight", 1));
                }
                continue;
            }
            String itemRoot = tierPath + ".items";
            if (tierSection == null) continue;
            for (String id : tierSection.getKeys(false)) {
                if (id.equalsIgnoreCase("items")) continue;
                String itemPath = itemRoot + "." + id;
                int weight = Math.max(0, settings.getInt(itemPath + ".weight", 0));
                String type = settings.getString(itemPath + ".type", "item").toLowerCase(Locale.ROOT);
                Material material = Material.matchMaterial(settings.getString(itemPath + ".material", ""));
                boolean valid = switch (type) {
                    case "custom-potion" -> !plugin.getPotionManager().getEnabledIds().isEmpty()
                            && plugin.getPotionManager().getEnabledIds().contains(settings.getString(itemPath + ".potion-id", ""));
                    case "artifact" -> plugin.getArtifactManager().get(settings.getString(itemPath + ".artifact-id", "")) != null;
                    case "golden-gift" -> true;
                    case "winter-consumable" -> List.of(WinterConsumablesManager.ICE_TRAP, WinterConsumablesManager.NORTH_WIND, WinterConsumablesManager.SNOW_WALL)
                            .contains(settings.getString(itemPath + ".item-id", ""));
                    default -> material != null && !material.isAir();
                };
                if (weight <= 0 || !valid) continue;
                entries.add(itemPath);
                totalWeight += weight;
            }
        }
        // If a customized/legacy config has no matching tier entries, use the nearest configured lower pools.
        if (entries.isEmpty()) {
            List<String> fallbackTiers = switch (rarity) {
                case "uncommon" -> List.of("common");
                case "rare" -> List.of("uncommon", "common");
                case "epic" -> List.of("rare", "uncommon", "common");
                case "legendary" -> List.of("epic", "rare", "uncommon", "common");
                default -> List.of();
            };
            for (String tier : fallbackTiers) {
                String tierPath = "grinch.drops." + tier;
                String itemRoot = tierPath + ".items";
                var section = settings.getConfigurationSection(itemRoot);
                if (section == null && settings.contains(tierPath + ".material")) {
                    Material material = Material.matchMaterial(settings.getString(tierPath + ".material", ""));
                    if (material != null && !material.isAir()) {
                        entries.add(tierPath);
                        totalWeight += Math.max(1, settings.getInt(tierPath + ".weight", 1));
                    }
                } else if (section != null) {
                    for (String id : section.getKeys(false)) {
                        String itemPath = itemRoot + "." + id;
                        int weight = Math.max(0, settings.getInt(itemPath + ".weight", 0));
                        String type = settings.getString(itemPath + ".type", "item").toLowerCase(Locale.ROOT);
                        Material material = Material.matchMaterial(settings.getString(itemPath + ".material", ""));
                        boolean valid = switch (type) {
                            case "custom-potion" -> plugin.getPotionManager().getEnabledIds().contains(settings.getString(itemPath + ".potion-id", ""));
                            case "artifact" -> plugin.getArtifactManager().get(settings.getString(itemPath + ".artifact-id", "")) != null;
                            case "golden-gift" -> true;
                            case "winter-consumable" -> List.of(WinterConsumablesManager.ICE_TRAP, WinterConsumablesManager.NORTH_WIND, WinterConsumablesManager.SNOW_WALL)
                                    .contains(settings.getString(itemPath + ".item-id", ""));
                            default -> material != null && !material.isAir();
                        };
                        if (weight > 0 && valid) {
                            entries.add(itemPath);
                            totalWeight += weight;
                        }
                    }
                }
                if (!entries.isEmpty()) break;
            }
            if (!entries.isEmpty()) plugin.getLogger().warning("Grinch loot: configured " + rarity
                    + " pools were empty; using a lower-tier fallback pool.");
        }
        if (entries.isEmpty()) plugin.getLogger().severe("Grinch loot: no valid weighted drops found in settings.yml.");

        for (int i = 0; i < rolls && totalWeight > 0; i++) {
            int selected = ThreadLocalRandom.current().nextInt(totalWeight);
            String selectedPath = null;
            for (String itemPath : entries) {
                selected -= Math.max(1, settings.getInt(itemPath + ".weight", 1));
                if (selected < 0) {
                    selectedPath = itemPath;
                    break;
                }
            }
            if (selectedPath == null) continue;
            String type = settings.getString(selectedPath + ".type", "item").toLowerCase(Locale.ROOT);
            Material material = Material.matchMaterial(settings.getString(selectedPath + ".material", ""));
            int amountMin = Math.max(1, settings.getInt(selectedPath + ".amount-min", 1));
            int amountMax = Math.max(amountMin, settings.getInt(selectedPath + ".amount-max", amountMin));
            int amount = ThreadLocalRandom.current().nextInt(amountMin, amountMax + 1);
            ItemStack item;
            switch (type) {
                case "custom-potion" -> item = plugin.getPotionManager().createPotion(
                        settings.getString(selectedPath + ".potion-id", ""));
                case "artifact" -> item = plugin.getArtifactManager().createItem(
                        settings.getString(selectedPath + ".artifact-id", ""));
                case "golden-gift" -> item = plugin.getGoldenGiftManager().createGift();
                case "winter-consumable" -> item = plugin.getWinterConsumablesManager().createItem(
                        settings.getString(selectedPath + ".item-id", ""));
                default -> {
                    if (material == null || material.isAir()) continue;
                    item = new ItemStack(material, Math.min(amount, material.getMaxStackSize()));
                }
            }
            if (item == null || item.getType() == Material.BARRIER) continue;
            var meta = item.getItemMeta();
            if (meta != null) {
                // Не добавляем персональный lore к обычным ресурсам:
                // различающийся ItemMeta мешает складывать одинаковые предметы в стак.
                item.setItemMeta(meta);
            }
            launchBossLoot(location, item);
        }

        // Особые кирки доступны только на редкости от редкой и выше.
        if (List.of("rare", "epic", "legendary").contains(rarity)) {
            double megaChance = Math.max(0.0, Math.min(1.0, settings.getDouble("grinch.mega-bulldozer-drop-chance", 0.03)));
            if (ThreadLocalRandom.current().nextDouble() < megaChance) {
                ItemStack mega = plugin.getCustomEnchantmentManager().createMegaBulldozer();
                launchBossLoot(location, mega);
            }
            double godsTouchChance = Math.max(0.0, Math.min(1.0, settings.getDouble("grinch.gods-touch-drop-chance", 0.03)));
            if (ThreadLocalRandom.current().nextDouble() < godsTouchChance) {
                ItemStack godsTouch = plugin.getCustomEnchantmentManager().createGodsTouch();
                launchBossLoot(location, godsTouch);
            }
        }
        if (List.of("rare", "epic", "legendary").contains(rarity)) {
            double potionChance = Math.max(0.0, Math.min(1.0,
                    settings.getDouble("grinch.custom-potion-drop-chance", 0.0)));
            List<String> potionIds = plugin.getPotionManager().getEnabledIds();
            if (!potionIds.isEmpty() && ThreadLocalRandom.current().nextDouble() < potionChance) {
                String potionId = potionIds.get(ThreadLocalRandom.current().nextInt(potionIds.size()));
                ItemStack potion = plugin.getPotionManager().createPotion(potionId);
                if (potion != null) launchBossLoot(location, potion);
            }
        }
    }

    /** Throws boss loot away from the boss and shows the item's display name above it. */
    private void launchBossLoot(Location origin, ItemStack stack) {
        if (origin.getWorld() == null || stack == null || stack.getType().isAir()) return;
        Item dropped = origin.getWorld().dropItem(origin.clone().add(0.0, 0.8, 0.0), stack);
        dropped.setPickupDelay(10);
        String displayName = stack.hasItemMeta() && stack.getItemMeta().hasDisplayName()
                ? stack.getItemMeta().getDisplayName()
                : stack.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        dropped.setCustomName("§e" + displayName);
        dropped.setCustomNameVisible(true);
        double angle = ThreadLocalRandom.current().nextDouble(0.0, Math.PI * 2.0);
        double horizontalSpeed = ThreadLocalRandom.current().nextDouble(0.65, 0.86);
        double verticalSpeed = ThreadLocalRandom.current().nextDouble(0.42, 0.53);
        dropped.setVelocity(new Vector(Math.cos(angle) * horizontalSpeed, verticalSpeed,
                Math.sin(angle) * horizontalSpeed));
    }


    private String normalizeRarity(String requested) {
        if (requested == null || requested.isBlank() || requested.equalsIgnoreCase("random")) {
            return selectEventRarity();
        }
        String value = requested.toLowerCase(Locale.ROOT);
        return switch (value) {
            case "common", "обычный", "обычная" -> "common";
            case "uncommon", "необычный", "необычная" -> "uncommon";
            case "rare", "редкий", "редкая" -> "rare";
            case "epic", "эпический", "эпическая" -> "epic";
            case "legendary", "легендарный", "легендарная" -> "legendary";
            default -> null;
        };
    }

    private String selectEventRarity() {
        var settings = plugin.getConfigManager().getSettings();
        String[] tiers = {"common", "uncommon", "rare", "epic", "legendary"};
        int total = 0;
        for (String tier : tiers) total += Math.max(0, settings.getInt("grinch.event-rarity-weights." + tier, 0));
        if (total <= 0) return "common";
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (String tier : tiers) {
            roll -= Math.max(0, settings.getInt("grinch.event-rarity-weights." + tier, 0));
            if (roll < 0) return tier;
        }
        return "common";
    }

    private void give(Player player, ItemStack item) {
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(item);
        leftovers.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
    }

    private void removeMinions() {
        for (UUID id : new HashSet<>(minionIds)) {
            Entity minion = Bukkit.getEntity(id);
            if (minion != null && !minion.isDead()) minion.remove();
        }
        minionIds.clear();
    }

    private void saveBossState(Entity boss) {
        state.set("boss.uuid", boss == null ? null : boss.getUniqueId().toString());
        if (boss != null) {
            state.set("boss.world", boss.getWorld().getName());
            state.set("boss.x", boss.getLocation().getBlockX());
            state.set("boss.z", boss.getLocation().getBlockZ());
        }
        state.set("damage", null);
        for (Map.Entry<UUID, Double> entry : damage.entrySet()) {
            String id = entry.getKey().toString();
            state.set("damage." + id, entry.getValue());
            state.set("names." + id, names.getOrDefault(entry.getKey(), plugin.getProgressManager().getName(entry.getKey())));
        }
        try {
            if (!stateFile.getParentFile().exists()) stateFile.getParentFile().mkdirs();
            state.save(stateFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить состояние Гринча: " + ex.getMessage());
        }
    }

    private void restoreExistingBoss() {
        String worldName = state.getString("boss.world");
        String uuidText = state.getString("boss.uuid");
        if (worldName == null || uuidText == null) return;
        World world = Bukkit.getWorld(worldName);
        if (world == null) return;
        try {
            UUID savedId = UUID.fromString(uuidText);
            int x = state.getInt("boss.x");
            int z = state.getInt("boss.z");
            world.getChunkAt(x >> 4, z >> 4).load();
            Entity found = Bukkit.getEntity(savedId);
            if (!(found instanceof Zombie boss) || boss.isDead() || !isBoss(boss)) {
                state.set("boss", null);
                saveBossState(null);
                return;
            }
            bossId = boss.getUniqueId();
            eventRarity = boss.getPersistentDataContainer().getOrDefault(rarityKey, PersistentDataType.STRING, "common");
            var restoredSettings = plugin.getConfigManager().getSettings();
            eventDamageMultiplier = Math.max(0.1, restoredSettings
                    .getDouble("grinch.rarities." + eventRarity + ".damage-multiplier", 1.0));
            double requestedMaxHealth = Math.max(1.0, restoredSettings.getDouble("grinch.health", 600.0)
                    * Math.max(0.1, restoredSettings.getDouble("grinch.rarities." + eventRarity + ".health-multiplier", 1.0)));
            double restoredMaxHealth = Math.min(1024.0, requestedMaxHealth);
            eventDamageTakenMultiplier = restoredMaxHealth / requestedMaxHealth;
            boss.getAttribute(Attribute.MAX_HEALTH).setBaseValue(restoredMaxHealth);
            boss.setHealth(Math.min(restoredMaxHealth, boss.getHealth()));
            damage.clear();
            names.clear();
            var damageSection = state.getConfigurationSection("damage");
            if (damageSection != null) {
                for (String id : damageSection.getKeys(false)) {
                    try {
                        UUID playerId = UUID.fromString(id);
                        damage.put(playerId, damageSection.getDouble(id));
                        names.put(playerId, state.getString("names." + id, plugin.getProgressManager().getName(playerId)));
                    } catch (IllegalArgumentException ignored) { }
                }
            }
            double max = boss.getAttribute(Attribute.MAX_HEALTH).getValue();
            String rarityName = plugin.getConfigManager().getSettings().getString("grinch.rarities." + eventRarity + ".name", "Обычная");
            String rarityColor = plugin.getConfigManager().getSettings().getString("grinch.rarities." + eventRarity + ".color", "§7");
            double displayedMaxHealth = max / eventDamageTakenMultiplier;
            bar = Bukkit.createBossBar("§2§lГРИНЧ §8[" + rarityColor + rarityName + "§8] §a" + (int) (boss.getHealth() / eventDamageTakenMultiplier) + " / " + (int) displayedMaxHealth + " HP", BarColor.GREEN, BarStyle.SEGMENTED_10);
            bar.setVisible(true);
            for (Player player : Bukkit.getOnlinePlayers()) bar.addPlayer(player);
            long interval = Math.max(10L, plugin.getConfigManager().getSettings().getLong("grinch.attack-interval-ticks", 40L));
            attackTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, interval, interval);
            Bukkit.broadcastMessage("§2§l✦ ГРИНЧ ВЕРНУЛСЯ! §aПродолжается незавершённая битва. §fРедкость: " + rarityColor + rarityName);
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Сохранённое состояние Гринча повреждено и будет сброшено.");
            state.set("boss", null);
            saveBossState(null);
        }
    }

    public void shutdown() {
        removeMinions();
        if (autoSpawnTask != null) autoSpawnTask.cancel();
        autoSpawnTask = null;
        if (attackTask != null) attackTask.cancel();
        attackTask = null;
        if (bar != null) bar.removeAll();
        bar = null;
        Entity boss = bossId == null ? null : Bukkit.getEntity(bossId);
        if (boss != null) saveBossState(boss);
    }

    public boolean isActive() {
        Entity active = bossId == null ? null : Bukkit.getEntity(bossId);
        return active != null && !active.isDead();
    }

    public void stopBoss() {
        removeMinions();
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
        eventRarity = "common";
        eventDamageMultiplier = 1.0;
        eventDamageTakenMultiplier = 1.0;
        state.set("boss", null);
        state.set("damage", null);
        state.set("names", null);
        try { state.save(stateFile); } catch (IOException ex) {
            plugin.getLogger().warning("Не удалось очистить состояние Гринча: " + ex.getMessage());
        }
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