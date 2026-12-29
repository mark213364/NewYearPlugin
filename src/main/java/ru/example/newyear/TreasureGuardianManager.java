package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.Vindicator;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class TreasureGuardianManager {
    private final NewYearPlugin plugin;
    private final NamespacedKey guardianKey;
    private final List<Vindicator> guardians = new ArrayList<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private BukkitTask attackTask;
    private String rarity = "rare";

    public TreasureGuardianManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        guardianKey = new NamespacedKey(plugin, "treasure_hunt_guardian");
    }

    public void spawn(Location center, String eventRarity) {
        clear();
        rarity = eventRarity;
        int count = switch (rarity) {
            case "rare" -> 2;
            case "epic" -> 3;
            case "legendary" -> 4;
            default -> 0;
        };
        if (count == 0 || center == null || center.getWorld() == null) return;

        Material[] gear = rarity.equals("legendary")
                ? new Material[]{Material.NETHERITE_HELMET, Material.NETHERITE_CHESTPLATE, Material.NETHERITE_LEGGINGS, Material.NETHERITE_BOOTS, Material.NETHERITE_AXE}
                : rarity.equals("epic")
                ? new Material[]{Material.DIAMOND_HELMET, Material.DIAMOND_CHESTPLATE, Material.DIAMOND_LEGGINGS, Material.DIAMOND_BOOTS, Material.DIAMOND_AXE}
                : new Material[]{Material.IRON_HELMET, Material.IRON_CHESTPLATE, Material.IRON_LEGGINGS, Material.IRON_BOOTS, Material.IRON_AXE};
        int sharpness = rarity.equals("legendary") ? 4 : rarity.equals("epic") ? 3 : 2;
        int protection = rarity.equals("legendary") ? 3 : rarity.equals("epic") ? 2 : 1;

        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            int x = center.getBlockX() + (int) Math.round(Math.cos(angle) * 5.0);
            int z = center.getBlockZ() + (int) Math.round(Math.sin(angle) * 5.0);
            var ground = center.getWorld().getHighestBlockAt(x, z);
            while (ground.getType() == Material.SNOW) ground = ground.getRelative(0, -1, 0);
            if (!ground.getType().isSolid() || ground.isLiquid()) continue;
            Location spawn = ground.getLocation().add(0.5, 1, 0.5);
            if (!spawn.getBlock().isEmpty() || !spawn.clone().add(0, 1, 0).getBlock().isEmpty()) continue;

            Vindicator guard = (Vindicator) center.getWorld().spawnEntity(spawn, EntityType.VINDICATOR);
            String color = rarity.equals("legendary") ? "§6" : rarity.equals("epic") ? "§d" : "§b";
            guard.setCustomName(color + "✦ Защитник сокровищ");
            guard.setCustomNameVisible(true);
            guard.setPersistent(true);
            guard.setRemoveWhenFarAway(false);
            guard.getPersistentDataContainer().set(guardianKey, PersistentDataType.BYTE, (byte) 1);
            EntityEquipment equipment = guard.getEquipment();
            if (equipment != null) {
                equipment.setHelmet(new ItemStack(gear[0]));
                equipment.setChestplate(new ItemStack(gear[1]));
                equipment.setLeggings(new ItemStack(gear[2]));
                equipment.setBoots(new ItemStack(gear[3]));
                ItemStack axe = new ItemStack(gear[4]);
                ItemMeta meta = axe.getItemMeta();
                if (meta != null) {
                    meta.addEnchant(Enchantment.SHARPNESS, sharpness, true);
                    axe.setItemMeta(meta);
                }
                equipment.setItemInMainHand(axe);
                equipment.setDropChance(EquipmentSlot.HAND, 0.0f);
                equipment.setHelmetDropChance(0.0f);
                equipment.setChestplateDropChance(0.0f);
                equipment.setLeggingsDropChance(0.0f);
                equipment.setBootsDropChance(0.0f);
                for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                    ItemStack piece = equipment.getItem(slot);
                    if (piece == null) continue;
                    ItemMeta pieceMeta = piece.getItemMeta();
                    if (pieceMeta != null) {
                        pieceMeta.addEnchant(Enchantment.PROTECTION, protection, true);
                        piece.setItemMeta(pieceMeta);
                    }
                }
            }
            guard.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, false, false));
            guardians.add(guard);
        }

        if (!guardians.isEmpty()) {
            Bukkit.broadcastMessage("§b❄ §fСокровища охраняют §e" + guardians.size() + " магических защитника§f!");
            attackTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        }
    }

    private void tick() {
        if (guardians.isEmpty()) { clear(); return; }
        long now = System.currentTimeMillis();
        for (Vindicator guard : new ArrayList<>(guardians)) {
            if (!guard.isValid() || guard.isDead()) {
                guardians.remove(guard);
                continue;
            }
            Player target = guard.getWorld().getPlayers().stream()
                    .filter(player -> player.getGameMode() != org.bukkit.GameMode.SPECTATOR)
                    .filter(player -> player.getLocation().distanceSquared(guard.getLocation()) <= 18 * 18)
                    .min(Comparator.comparingDouble(player -> player.getLocation().distanceSquared(guard.getLocation())))
                    .orElse(null);
            if (target == null) continue;
            guard.setTarget(target);
            if (now < cooldowns.getOrDefault(guard.getUniqueId(), 0L)) continue;
            cooldowns.put(guard.getUniqueId(), now + 6500L);

            Vector direction = target.getEyeLocation().toVector().subtract(guard.getEyeLocation().toVector()).normalize();
            Snowball bolt = guard.launchProjectile(Snowball.class);
            bolt.setVelocity(direction.multiply(rarity.equals("legendary") ? 1.7 : 1.4));
            guard.getWorld().spawnParticle(Particle.END_ROD, guard.getEyeLocation(), 14, 0.25, 0.25, 0.25, 0.03);
            guard.getWorld().playSound(guard.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 0.8f, 0.8f);

            double radius = rarity.equals("legendary") ? 4.0 : rarity.equals("epic") ? 3.0 : 2.0;
            double damage = rarity.equals("legendary") ? 5.0 : rarity.equals("epic") ? 3.5 : 2.5;
            for (Player nearby : guard.getWorld().getPlayers()) {
                if (nearby.getLocation().distanceSquared(target.getLocation()) > radius * radius) continue;
                nearby.damage(damage, guard);
                nearby.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 60, rarity.equals("legendary") ? 1 : 0));
                if (rarity.equals("legendary")) nearby.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 60, 0));
                nearby.getWorld().spawnParticle(Particle.SNOWFLAKE, nearby.getLocation().add(0, 1, 0), 24, 0.8, 0.8, 0.8, 0.03);
            }
            guard.getWorld().playSound(target.getLocation(), Sound.BLOCK_BEACON_AMBIENT, 0.8f, 0.7f);
        }
        if (guardians.isEmpty()) clear();
    }

    public void clear() {
        if (attackTask != null) {
            attackTask.cancel();
            attackTask = null;
        }
        for (Vindicator guard : new ArrayList<>(guardians)) if (guard.isValid()) guard.remove();
        guardians.clear();
        cooldowns.clear();
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (entity.getPersistentDataContainer().has(guardianKey, PersistentDataType.BYTE)) entity.remove();
            }
        }
    }
}
