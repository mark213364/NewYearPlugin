package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

public class HolidayBossManager implements Listener {
    private final NewYearPlugin plugin;
    private final NamespacedKey bossKey;
    private final NamespacedKey minionKey;
    private final Map<String, BossState> active = new HashMap<>();

    private static final Map<String, BossSpec> SPECS = Map.of(
            "krampus", new BossSpec("Крампус", EntityType.ZOMBIE, 600.0, 10.0, BarColor.RED),
            "tree", new BossSpec("Проклятая ёлка", EntityType.RAVAGER, 800.0, 8.0, BarColor.PURPLE),
            "golem", new BossSpec("Снежный голем", EntityType.SNOW_GOLEM, 450.0, 6.0, BarColor.BLUE)
    );
    private static final List<String> RARITIES = List.of("common", "uncommon", "rare", "epic", "legendary");
    private final NamespacedKey rarityKey;

    public HolidayBossManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.bossKey = new NamespacedKey(plugin, "holiday_boss");
        this.minionKey = new NamespacedKey(plugin, "holiday_boss_minion");
        this.rarityKey = new NamespacedKey(plugin, "holiday_boss_rarity");
    }

    public boolean isBossMinion(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(minionKey, PersistentDataType.BYTE);
    }

    public Set<String> getBossIds() {
        return SPECS.keySet();
    }

    public boolean isActive(String id) {
        BossState state = active.get(id);
        return state != null && state.entity != null && !state.entity.isDead();
    }

    public Location getBossLocation(String id) {
        BossState state = active.get(id);
        return state == null || state.entity == null || state.entity.isDead() ? null : state.entity.getLocation().clone();
    }

    public boolean isBoss(Entity entity) {
        return entity != null && entity.getPersistentDataContainer().has(bossKey, PersistentDataType.STRING);
    }

    public boolean isValidRarity(String rarity) {
        return rarity != null && RARITIES.contains(rarity.toLowerCase(Locale.ROOT));
    }

    public void startBoss(String id, Location location) {
        startBoss(id, location, "common");
    }

    public void startBoss(String id, Location location, String requestedRarity) {
        BossSpec spec = SPECS.get(id.toLowerCase(Locale.ROOT));
        if (spec == null) throw new IllegalArgumentException("Unknown boss: " + id);
        String rarity = requestedRarity == null ? "" : requestedRarity.toLowerCase(Locale.ROOT);
        if (!isValidRarity(rarity)) {
            Bukkit.broadcastMessage("§cНеизвестная редкость. Используйте common, uncommon, rare, epic или legendary.");
            return;
        }
        if (isActive(id)) {
            Bukkit.broadcastMessage("§c" + spec.name + " уже находится в мире.");
            return;
        }
        if (location == null || location.getWorld() == null) return;

        var bossSettings = plugin.getConfigManager().getSettings();
        LivingEntity entity = (LivingEntity) location.getWorld().spawnEntity(location, spec.type);
        String rarityName = bossSettings.getString("holiday-bosses.rarities." + rarity + ".name", rarity);
        String rarityColor = bossSettings.getString("holiday-bosses.rarities." + rarity + ".color", "§7");
        entity.setCustomName("§l§d" + spec.name + " §8[" + rarityColor + rarityName + "§8]");
        entity.setCustomNameVisible(true);
        entity.setPersistent(true);
        if (entity instanceof Mob mob) mob.setRemoveWhenFarAway(false);
        entity.getPersistentDataContainer().set(bossKey, PersistentDataType.STRING, id.toLowerCase(Locale.ROOT));
        entity.getPersistentDataContainer().set(rarityKey, PersistentDataType.STRING, rarity);
        String rarityPath = "holiday-bosses.rarities." + rarity;
        double healthMultiplier = Math.max(0.1, bossSettings.getDouble(rarityPath + ".health-multiplier", 1.0));
        double damageMultiplier = Math.max(0.1, bossSettings.getDouble(rarityPath + ".damage-multiplier", 1.0));
        double requestedHealth = Math.max(1.0, bossSettings.getDouble("holiday-bosses." + id + ".health", spec.health) * healthMultiplier);
        double configuredHealth = Math.min(1024.0, requestedHealth);
        double damageTakenMultiplier = configuredHealth / requestedHealth;
        double configuredDamage = Math.max(1.0, bossSettings.getDouble("holiday-bosses." + id + ".attack-damage", spec.damage) * damageMultiplier);
        var maxHealth = entity.getAttribute(Attribute.MAX_HEALTH);
        if (maxHealth != null) maxHealth.setBaseValue(configuredHealth);
        var attack = entity.getAttribute(Attribute.ATTACK_DAMAGE);
        if (attack != null) attack.setBaseValue(configuredDamage);
        var speed = entity.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(id.equals("golem") ? 0.28 : 0.32);
        entity.setHealth(configuredHealth);
        // Attribute.SCALE enlarges both the rendered model and its hitbox.
        var scale = entity.getAttribute(Attribute.SCALE);
        if (scale != null) scale.setBaseValue(2.0);

        if (id.equals("tree") && entity.getEquipment() != null) {
            entity.getEquipment().setHelmet(new ItemStack(Material.OAK_LEAVES));
            entity.getEquipment().setChestplate(new ItemStack(Material.DARK_OAK_LOG));
        }
        if (id.equals("krampus") && entity.getEquipment() != null) {
            entity.getEquipment().setHelmet(new ItemStack(Material.CARVED_PUMPKIN));
            entity.getEquipment().setItemInMainHand(new ItemStack(Material.IRON_SWORD));
        }
        if (id.equals("golem") && entity instanceof Snowman snowman) {
            snowman.setDerp(true);
        }

        BossBar bar = Bukkit.createBossBar("§d" + spec.name + " §8[" + rarityColor + rarityName + "§8] §c" + (int) configuredHealth + " / " + (int) configuredHealth + " HP",
                spec.color, BarStyle.SEGMENTED_10);
        bar.setVisible(true);
        for (Player player : Bukkit.getOnlinePlayers()) bar.addPlayer(player);
        BossState state = new BossState(id, entity, bar, new HashMap<>(), damageTakenMultiplier);
        active.put(id, state);
        state.task = Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(state), 40L, 40L);
        Bukkit.broadcastMessage("§6✦ §dПоявился босс: §f" + spec.name + " §8[" + rarityColor + rarityName + "§8]§d! §7Здоровье: §c" + (int) configuredHealth + " §7Урон: §c" + String.format(Locale.ROOT, "%.1f", configuredDamage) + " §7Координаты: "
                + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());
    }

    private void tick(BossState state) {
        if (state.entity == null || state.entity.isDead() || !state.entity.isValid()) {
            cleanup(state.id);
            return;
        }
        BossSpec spec = SPECS.get(state.id);
        double max = Objects.requireNonNull(state.entity.getAttribute(Attribute.MAX_HEALTH)).getValue();
        state.bar.setProgress(Math.max(0.0, Math.min(1.0, state.entity.getHealth() / max)));
        String rarity = state.entity.getPersistentDataContainer().getOrDefault(rarityKey, PersistentDataType.STRING, "common");
        var settings = plugin.getConfigManager().getSettings();
        String rarityName = settings.getString("holiday-bosses.rarities." + rarity + ".name", rarity);
        String rarityColor = settings.getString("holiday-bosses.rarities." + rarity + ".color", "§7");
        state.bar.setTitle("§d" + spec.name + " §8[" + rarityColor + rarityName + "§8] §c" + (int) state.entity.getHealth() + " / " + (int) max + " HP");

        state.ticks += 40;
        List<Player> nearby = state.entity.getWorld().getPlayers().stream()
                .filter(p -> p.getLocation().distanceSquared(state.entity.getLocation()) <= 24 * 24)
                .toList();
        if (nearby.isEmpty()) return;

        double healthRatio = state.entity.getHealth() / max;
        if (healthRatio <= 0.50 && state.phase < 2) {
            state.phase = 2;
            Bukkit.broadcastMessage("§c" + spec.name + " входит во вторую фазу!");
        }
        if (healthRatio <= 0.25 && state.phase < 3) {
            state.phase = 3;
            Bukkit.broadcastMessage("§4" + spec.name + " впадает в ярость!");
        }
        if (state.id.equals("krampus")) krampusAttack(state, nearby);
        else if (state.id.equals("tree")) treeAttack(state, nearby);
        else snowGolemAttack(state, nearby);
    }

    private void krampusAttack(BossState state, List<Player> nearby) {
        Player target = nearest(state.entity, nearby);
        if (state.ticks % 120 == 0) {
            target.damage(14.0, state.entity);
            target.setFireTicks(60);
            target.setVelocity(target.getLocation().toVector().subtract(state.entity.getLocation().toVector())
                    .normalize().multiply(1.1).setY(0.45));
            target.sendMessage("§cКрампус ударил цепью и поджёг вас!");
        } else if (state.ticks % 80 == 0) {
            Vector pull = state.entity.getLocation().toVector().subtract(target.getLocation().toVector()).normalize().multiply(0.9);
            target.setVelocity(pull.setY(0.25));
            target.damage(8.0, state.entity);
            target.sendMessage("§4Крампус притянул вас цепью!");
        }
        if (state.ticks % 240 == 0) {
            for (int i = 0; i < 3; i++) {
                Zombie minion = (Zombie) state.entity.getWorld().spawnEntity(
                        state.entity.getLocation().add(Math.cos(i * 2.1) * 2, 0, Math.sin(i * 2.1) * 2), EntityType.ZOMBIE);
                minion.setCustomName("§2Прислужник Крампуса");
                minion.setCustomNameVisible(true);
                minion.getPersistentDataContainer().set(minionKey, PersistentDataType.BYTE, (byte) 1);
                state.minionIds.add(minion.getUniqueId());
                minion.setTarget(target);
            }
        }
        if (state.entity.getHealth() <= state.entity.getAttribute(Attribute.MAX_HEALTH).getValue() * 0.30) {
            if (state.ticks % 40 == 0) target.damage(16.0, state.entity);
        }
    }

    private void treeAttack(BossState state, List<Player> nearby) {
        if (state.ticks % 40 == 0) {
            for (Player player : nearby) {
                if (player.getLocation().distanceSquared(state.entity.getLocation()) <= 5 * 5) {
                    player.damage(4.0, state.entity);
                    player.sendMessage("§5Тёмная аура ёлки обжигает вас!");
                }
            }
        }
        if (state.ticks % 80 == 0) {
            for (Player player : nearby) {
                if (player.getLocation().distanceSquared(state.entity.getLocation()) <= 9 * 9) {
                    player.damage(10.0, state.entity);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, 2));
                    player.sendMessage("§5Корни проклятой ёлки опутали ваши ноги!");
                }
            }
        }
        if (state.ticks % 160 == 0) {
            for (Player player : nearby) {
                if (player.getLocation().distanceSquared(state.entity.getLocation()) <= 6 * 6) {
                    player.damage(12.0, state.entity);
                    player.setVelocity(player.getLocation().toVector().subtract(state.entity.getLocation().toVector())
                            .normalize().multiply(0.9).setY(0.35));
                    player.sendMessage("§5Проклятые шишки взорвались рядом с вами!");
                }
            }
        }
        if (state.ticks % 240 == 0) {
            Player target = nearest(state.entity, nearby);
            for (int i = 0; i < 2; i++) {
                Vex vex = (Vex) state.entity.getWorld().spawnEntity(state.entity.getLocation(), EntityType.VEX);
                vex.setCustomName("§5Проклятая игрушка");
                vex.getPersistentDataContainer().set(minionKey, PersistentDataType.BYTE, (byte) 1);
                state.minionIds.add(vex.getUniqueId());
                vex.setTarget(target);
            }
        }
    }

    private void snowGolemAttack(BossState state, List<Player> nearby) {
        Player target = nearest(state.entity, nearby);
        if (state.ticks % 80 == 0) {
            for (int i = 0; i < 3; i++) {
                Snowball ball = state.entity.launchProjectile(Snowball.class);
                Vector direction = target.getEyeLocation().toVector().subtract(state.entity.getEyeLocation().toVector())
                        .normalize().add(new Vector((i - 1) * 0.10, 0, 0)).normalize();
                ball.setVelocity(direction.multiply(1.35));
                ball.getPersistentDataContainer().set(bossKey, PersistentDataType.STRING, "golem_projectile");
            }
        }
        if (state.ticks % 160 == 0) {
            for (Player player : nearby) {
                if (player.getLocation().distanceSquared(state.entity.getLocation()) <= 7 * 7) {
                    player.damage(12.0, state.entity);
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1));
                    player.sendMessage("§bЛедяная волна снежного голема накрыла вас!");
                }
            }
        }
        if (state.ticks % 240 == 0) {
            for (int i = 0; i < 2; i++) {
                Snowman minion = (Snowman) state.entity.getWorld().spawnEntity(state.entity.getLocation(), EntityType.SNOW_GOLEM);
                minion.setCustomName("§fМалый снежный голем");
                minion.getPersistentDataContainer().set(minionKey, PersistentDataType.BYTE, (byte) 1);
                state.minionIds.add(minion.getUniqueId());
            }
        }
    }

    private Player nearest(Entity boss, List<Player> players) {
        return players.stream().min(Comparator.comparingDouble(p -> p.getLocation().distanceSquared(boss.getLocation())))
                .orElseThrow();
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBossDamageReduction(org.bukkit.event.entity.EntityDamageEvent event) {
        if (!isBoss(event.getEntity())) return;
        String id = event.getEntity().getPersistentDataContainer().get(bossKey, PersistentDataType.STRING);
        BossState state = active.get(id);
        if (state != null && state.damageTakenMultiplier < 1.0) {
            event.setDamage(event.getDamage() * state.damageTakenMultiplier);
        }
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.MONITOR, ignoreCancelled = true)
    public void onBossDamage(EntityDamageByEntityEvent event) {
        if (!isBoss(event.getEntity()) || event.getFinalDamage() <= 0.0) return;
        Player attacker = null;
        if (event.getDamager() instanceof Player player) attacker = player;
        else if (event.getDamager() instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) attacker = player;
        if (attacker == null) return;
        String id = event.getEntity().getPersistentDataContainer().get(bossKey, PersistentDataType.STRING);
        BossState state = active.get(id);
        if (state != null) {
            state.damage.merge(attacker.getUniqueId(), event.getFinalDamage(), Double::sum);
            state.deathsAtFirstHit.putIfAbsent(attacker.getUniqueId(), plugin.getProgressManager().getStat(attacker.getUniqueId(), "deaths"));
        }
        if (state != null) {
            double max = Objects.requireNonNull(state.entity.getAttribute(Attribute.MAX_HEALTH)).getValue();
            double remaining = Math.max(0.0, state.entity.getHealth() - event.getFinalDamage());
            state.bar.setProgress(Math.max(0.0, Math.min(1.0, remaining / max)));
        }
    }

    @EventHandler
    public void onGolemProjectileHit(ProjectileHitEvent event) {
        if (!"golem_projectile".equals(event.getEntity().getPersistentDataContainer().get(bossKey, PersistentDataType.STRING))) return;
        if (event.getHitEntity() instanceof Player player) {
            player.damage(8.0);
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 1));
            player.sendMessage("§bЛедяной снаряд снежного голема попал в вас!");
        }
        event.getEntity().remove();
    }

    @EventHandler
    public void onBossDeath(EntityDeathEvent event) {
        if (!isBoss(event.getEntity())) return;
        String id = event.getEntity().getPersistentDataContainer().get(bossKey, PersistentDataType.STRING);
        if (id == null || !SPECS.containsKey(id)) return;
        BossState state = active.get(id);
        event.getDrops().clear();
        if (state != null) {
            for (UUID uuid : state.damage.keySet()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null) continue;
                String stat = switch (id) {
                    case "krampus" -> "krampus_kills";
                    case "tree" -> "cursed_tree_kills";
                    default -> "snow_golem_kills";
                };
                plugin.getProgressManager().addStat(player, stat, 1);
                int deathsAtStart = state.deathsAtFirstHit.getOrDefault(uuid, plugin.getProgressManager().getStat(uuid, "deaths"));
                if (plugin.getProgressManager().getStat(uuid, "deaths") <= deathsAtStart)
                    plugin.getProgressManager().unlockSecretAchievement(player, "secret_flawless_boss", 25);
                String rarity = event.getEntity().getPersistentDataContainer().getOrDefault(rarityKey, PersistentDataType.STRING, "common");
                double rewardMultiplier = Math.max(0.1, plugin.getConfigManager().getSettings().getDouble("holiday-bosses.rarities." + rarity + ".reward-multiplier", 1.0));
                plugin.getNewYearPassManager().addXp(player, (int) Math.round(100 * rewardMultiplier), "победа над боссом");
                long coins = Math.round(plugin.getSnowCoinManager().reward("bosses." + id) * rewardMultiplier);
                plugin.getSnowCoinManager().rewardPlayer(player, coins, "победа над боссом");
                give(player, new ItemStack(Material.EMERALD, Math.max(1, (int) Math.round(8 * rewardMultiplier))));
                give(player, new ItemStack(id.equals("krampus") ? Material.CRYING_OBSIDIAN
                        : id.equals("tree") ? Material.DARK_OAK_SAPLING : Material.BLUE_ICE,
                        Math.max(1, (int) Math.round(2 * rewardMultiplier))));
                player.sendMessage("§aВы получили награду за участие в победе над боссом!");
            }
        }
        Location lootLocation = event.getEntity().getLocation().clone();
        String defeatedRarity = event.getEntity().getPersistentDataContainer().getOrDefault(rarityKey, PersistentDataType.STRING, "common");
        Bukkit.getScheduler().runTask(plugin, () -> dropBossLoot(lootLocation, defeatedRarity));
        Bukkit.broadcastMessage("§6✦ §aБосс " + SPECS.get(id).name + " повержен!");
        cleanup(id);
    }

    /** Drops a shared rarity-tiered loot pool, using the same configured pools as the Grinch. */
    private void dropBossLoot(Location location, String rarity) {
        if (location.getWorld() == null) return;
        var settings = plugin.getConfigManager().getSettings();
        String rarityPath = "grinch.rarities." + rarity;
        int min = Math.max(1, settings.getInt(rarityPath + ".loot-rolls-min", 2));
        int max = Math.max(min, settings.getInt(rarityPath + ".loot-rolls-max", 3));
        int rolls = java.util.concurrent.ThreadLocalRandom.current().nextInt(min, max + 1);
        List<String> pools = switch (rarity.toLowerCase(Locale.ROOT)) {
            case "common" -> List.of("common");
            case "uncommon" -> List.of("uncommon", "common");
            case "rare" -> List.of("rare", "uncommon");
            case "epic" -> List.of("epic", "rare");
            case "legendary" -> List.of("legendary", "epic", "rare");
            default -> List.of("common");
        };
        List<String> entries = new ArrayList<>();
        int totalWeight = 0;
        for (String tier : pools) {
            String root = "grinch.drops." + tier + ".items";
            var section = settings.getConfigurationSection(root);
            if (section == null) continue;
            for (String key : section.getKeys(false)) {
                String path = root + "." + key;
                int weight = Math.max(0, settings.getInt(path + ".weight", 0));
                String type = settings.getString(path + ".type", "item").toLowerCase(Locale.ROOT);
                Material material = Material.matchMaterial(settings.getString(path + ".material", ""));
                boolean valid = switch (type) {
                    case "custom-potion" -> plugin.getPotionManager().getEnabledIds().contains(settings.getString(path + ".potion-id", ""));
                    case "artifact" -> plugin.getArtifactManager().get(settings.getString(path + ".artifact-id", "")) != null;
                    case "golden-gift" -> true;
                    case "winter-consumable" -> List.of(WinterConsumablesManager.ICE_TRAP, WinterConsumablesManager.NORTH_WIND, WinterConsumablesManager.SNOW_WALL).contains(settings.getString(path + ".item-id", ""));
                    default -> material != null && !material.isAir();
                };
                if (weight > 0 && valid) {
                    entries.add(path);
                    totalWeight += weight;
                }
            }
        }
        for (int i = 0; i < rolls && totalWeight > 0; i++) {
            int roll = java.util.concurrent.ThreadLocalRandom.current().nextInt(totalWeight);
            String selected = null;
            for (String path : entries) {
                roll -= settings.getInt(path + ".weight", 0);
                if (roll < 0) { selected = path; break; }
            }
            if (selected == null) continue;
            String type = settings.getString(selected + ".type", "item").toLowerCase(Locale.ROOT);
            Material material = Material.matchMaterial(settings.getString(selected + ".material", ""));
            int amountMin = Math.max(1, settings.getInt(selected + ".amount-min", 1));
            int amountMax = Math.max(amountMin, settings.getInt(selected + ".amount-max", amountMin));
            int amount = java.util.concurrent.ThreadLocalRandom.current().nextInt(amountMin, amountMax + 1);
            ItemStack item = switch (type) {
                case "custom-potion" -> plugin.getPotionManager().createPotion(settings.getString(selected + ".potion-id", ""));
                case "artifact" -> plugin.getArtifactManager().createItem(settings.getString(selected + ".artifact-id", ""));
                case "golden-gift" -> plugin.getGoldenGiftManager().createGift();
                case "winter-consumable" -> plugin.getWinterConsumablesManager().createItem(settings.getString(selected + ".item-id", ""));
                default -> material == null || material.isAir() ? null : new ItemStack(material, Math.min(amount, material.getMaxStackSize()));
            };
            if (item != null && item.getType() != Material.BARRIER) launchBossLoot(location, item);
        }
    }

    /**
     * Throws each boss reward away from the boss and displays its name above the dropped item.
     */
    private void launchBossLoot(Location origin, ItemStack stack) {
        if (origin.getWorld() == null || stack == null || stack.getType().isAir()) return;

        Location dropLocation = origin.clone().add(0.0, 0.8, 0.0);
        Item dropped = origin.getWorld().dropItem(dropLocation, stack);
        dropped.setPickupDelay(10);

        String displayName;
        if (stack.hasItemMeta() && stack.getItemMeta().hasDisplayName()) {
            displayName = stack.getItemMeta().getDisplayName();
        } else {
            displayName = stack.getType().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        }
        dropped.setCustomName("§e" + displayName);
        dropped.setCustomNameVisible(true);

        double angle = java.util.concurrent.ThreadLocalRandom.current().nextDouble(0.0, Math.PI * 2.0);
        double horizontalSpeed = java.util.concurrent.ThreadLocalRandom.current().nextDouble(0.65, 0.86);
        double verticalSpeed = java.util.concurrent.ThreadLocalRandom.current().nextDouble(0.42, 0.53);
        dropped.setVelocity(new Vector(
                Math.cos(angle) * horizontalSpeed,
                verticalSpeed,
                Math.sin(angle) * horizontalSpeed
        ));
        }
    }

    private void give(Player player, ItemStack item) {
        player.getInventory().addItem(item).values().forEach(leftover ->
                player.getWorld().dropItemNaturally(player.getLocation(), leftover));
    }

    private void cleanup(String id) {
        BossState state = active.remove(id);
        if (state == null) return;
        if (state.task != null) state.task.cancel();
        state.bar.removeAll();
        for (UUID minionId : state.minionIds) {
            Entity minion = Bukkit.getEntity(minionId);
            if (minion != null && minion.isValid()) minion.remove();
        }
        state.minionIds.clear();
    }

    public void stopBoss(String id) {
        BossState state = active.get(id);
        if (state == null) return;
        if (state.entity != null && !state.entity.isDead()) state.entity.remove();
        cleanup(id);
    }

    public void shutdown() {
        for (String id : new ArrayList<>(active.keySet())) stopBoss(id);
    }

    private record BossSpec(String name, EntityType type, double health, double damage, BarColor color) { }

    private static final class BossState {
        private final String id;
        private final LivingEntity entity;
        private final BossBar bar;
        private final Map<UUID, Double> damage;
        private final double damageTakenMultiplier;
        private final Map<UUID, Integer> deathsAtFirstHit = new HashMap<>();
        private final Set<UUID> minionIds = new HashSet<>();
        private BukkitTask task;
        private int ticks;
        private int phase = 1;

        private BossState(String id, LivingEntity entity, BossBar bar, Map<UUID, Double> damage, double damageTakenMultiplier) {
            this.id = id;
            this.entity = entity;
            this.bar = bar;
            this.damage = damage;
            this.damageTakenMultiplier = damageTakenMultiplier;
        }
    }
}
