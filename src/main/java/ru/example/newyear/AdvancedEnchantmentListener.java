package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

public final class AdvancedEnchantmentListener implements Listener {
    private final NewYearPlugin plugin;
    private final Set<UUID> mining = new HashSet<>();
    private final Set<UUID> jumpBoosted = new HashSet<>();
    private final Map<Block, Material> temporaryLava = new HashMap<>();
    private final NamespacedKey demolitionKey;

    public AdvancedEnchantmentListener(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.demolitionKey = new NamespacedKey(plugin, "projectile_demolition");
    }

    private int level(ItemStack item, String id) {
        return plugin.getCustomEnchantmentManager().level(item, id);
    }
    private boolean enabled(String id) {
        return plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enabled", true)
                && plugin.getConfigManager().getSettings().getBoolean("custom-enchantments.enchants." + id + ".enabled", true);
    }
    private int scaled(int lvl, int base, int step) { return base + Math.max(0, lvl - 1) * step; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCombat(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity victim)) return;
        Player attacker;
        ItemStack weapon;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
            weapon = player.getInventory().getItemInMainHand();
        } else if (event.getDamager() instanceof Trident trident
                && trident.getShooter() instanceof Player player) {
            attacker = player;
            weapon = trident.getItemStack();
        } else return;
        if (attacker.equals(victim) || weapon == null || weapon.getType().isAir()) return;

        var enchants = plugin.getCustomEnchantmentManager();
        int vamp = enabled("vampirism") && enchants.supports("vampirism", weapon.getType()) ? level(weapon, "vampirism") : 0;
        if (vamp > 0 && Math.random() < 0.25 + 0.15 * (vamp - 1)) {
            double heal = Math.min(4.0, 1.0 + vamp);
            var maxHealth = attacker.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            if (maxHealth != null) attacker.setHealth(Math.min(attacker.getHealth() + heal, maxHealth.getValue()));
        }
        int poison = enabled("poison") && enchants.supports("poison", weapon.getType()) ? level(weapon, "poison") : 0;
        if (poison > 0 && Math.random() < 0.18 + 0.08 * (poison - 1))
            victim.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 40 + poison * 20, Math.min(2, poison - 1)));
        int detection = enabled("detection") && enchants.supports("detection", weapon.getType()) ? level(weapon, "detection") : 0;
        if (detection > 0 && Math.random() < 0.25 + 0.15 * (detection - 1))
            victim.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 60 + detection * 40, 0));
        int oxidation = enabled("oxidation") && enchants.supports("oxidation", weapon.getType()) ? level(weapon, "oxidation") : 0;
        if (oxidation > 0 && victim instanceof Player target) {
            int extra = 1 + oxidation;
            for (ItemStack armor : target.getInventory().getArmorContents()) {
                if (armor == null || armor.getType().isAir() || !(armor.getItemMeta() instanceof Damageable damageable)) continue;
                damageable.setDamage(Math.min(armor.getType().getMaxDurability() - 1, damageable.getDamage() + extra));
                armor.setItemMeta((org.bukkit.inventory.meta.ItemMeta) damageable);
            }
        }
        int attraction = enabled("attraction") && enchants.supports("attraction", weapon.getType()) ? level(weapon, "attraction") : 0;
        if (attraction > 0) {
            Vector pull = attacker.getLocation().toVector().subtract(victim.getLocation().toVector()).normalize()
                    .multiply(0.35 + attraction * 0.12);
            pull.setY(Math.min(0.35, pull.getY() + 0.12));
            victim.setVelocity(pull);
        }
        int stupor = enabled("stupor") && weapon.getType() == Material.MACE ? level(weapon, "stupor") : 0;
        if (stupor > 0 && attacker.getFallDistance() > 0.1f) {
            for (Entity nearby : attacker.getNearbyEntities(3 + stupor, 2 + stupor, 3 + stupor)) {
                if (nearby instanceof Player target && !target.equals(attacker)
                        && target.getLocation().getY() < attacker.getLocation().getY())
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 30 + stupor * 20, Math.min(2, stupor - 1)));
            }
        }
        int power = enabled("power") && weapon.getType() == Material.MACE ? level(weapon, "power") : 0;
        if (power > 0 && victim instanceof Player target) {
            for (ItemStack armor : target.getInventory().getArmorContents()) {
                if (armor == null || armor.getType().isAir() || !(armor.getItemMeta() instanceof Damageable damageable)) continue;
                damageable.setDamage(Math.min(armor.getType().getMaxDurability() - 1, damageable.getDamage() + 2 + power * 2));
                armor.setItemMeta((org.bukkit.inventory.meta.ItemMeta) damageable);
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (!(event.getEntity().getShooter() instanceof Player player)) return;
        ItemStack weapon = player.getInventory().getItemInMainHand();
        var enchants = plugin.getCustomEnchantmentManager();
        int sniper = enabled("sniper") && enchants.supports("sniper", weapon.getType()) ? level(weapon, "sniper") : 0;
        if (sniper > 0 && (event.getEntity() instanceof Arrow || event.getEntity() instanceof SpectralArrow))
            event.getEntity().setVelocity(event.getEntity().getVelocity().multiply(1.0 + 0.12 * sniper));
        int demolition = enabled("demolition") && enchants.supports("demolition", weapon.getType()) ? level(weapon, "demolition") : 0;
        if (demolition > 0) event.getEntity().getPersistentDataContainer().set(demolitionKey, PersistentDataType.INTEGER, demolition);
    }

    @EventHandler(ignoreCancelled = true)
    public void onProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        if (!(projectile.getShooter() instanceof Player player)) return;
        ItemStack weapon = player.getInventory().getItemInMainHand();
        int demolition = enabled("demolition") ? projectile.getPersistentDataContainer().getOrDefault(demolitionKey, PersistentDataType.INTEGER, 0) : 0;
        if (demolition > 0 && Math.random() < 0.12 + 0.08 * (demolition - 1))
            projectile.getWorld().createExplosion(projectile.getLocation(), 1.0f + demolition * 0.25f, false, false, player);
        ItemStack thrownTrident = projectile instanceof Trident tridentItem ? tridentItem.getItemStack() : weapon;
        int scout = enabled("scout") ? level(thrownTrident, "scout") : 0;
        if (scout > 0 && projectile instanceof Trident && event.getHitBlock() != null) {
            Vector pull = projectile.getLocation().toVector().subtract(player.getLocation().toVector()).normalize()
                    .multiply(0.8 + scout * 0.25);
            pull.setY(Math.max(0.35, pull.getY()));
            player.setVelocity(pull);
        }
        int returning = enabled("return") ? level(thrownTrident, "return") : 0;
        if (returning > 0 && projectile instanceof Trident trident && Math.random() < 0.35 + 0.2 * (returning - 1)) {
            ItemStack returned = trident.getItemStack().clone();
            trident.remove();
            Map<Integer, ItemStack> overflow = player.getInventory().addItem(returned);
            overflow.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (mining.contains(player.getUniqueId())) return;
        int experienced = enabled("experienced") ? level(tool, "experienced") : 0;
        if (experienced > 0) event.setExpToDrop(event.getExpToDrop() * (1 + experienced));

        int web = enabled("web") ? level(tool, "web") : 0;
        if (web <= 0 || !tool.getType().name().endsWith("PICKAXE")) return;

        var enchantments = plugin.getCustomEnchantmentManager();
        int bulldozer = enabled("bulldozer") ? level(tool, "bulldozer") : 0;
        Block origin = event.getBlock();
        Material veinType = origin.getType();
        if (veinType.isAir() || veinType.getHardness() < 0) return;

        event.setCancelled(true);
        mining.add(player.getUniqueId());
        try {
            // When both enchantments are present, mine the bulldozer area and
            // the connected vein as one deduplicated operation.
            Set<Block> targets = new LinkedHashSet<>();
            if (bulldozer > 0) {
                if (bulldozer == 1) {
                    Vector direction = player.getEyeLocation().getDirection();
                    boolean verticalPlane = Math.abs(direction.getY()) > 0.65;
                    for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
                        Block target = verticalPlane ? origin.getRelative(a, 0, b)
                                : Math.abs(direction.getX()) > Math.abs(direction.getZ())
                                ? origin.getRelative(0, a, b) : origin.getRelative(a, b, 0);
                        if (isSafeAreaBlock(target)) targets.add(target);
                    }
                } else {
                    for (int x = -1; x <= 1; x++)
                        for (int y = -1; y <= 1; y++)
                            for (int z = -1; z <= 1; z++) {
                                Block target = origin.getRelative(x, y, z);
                                if (isSafeAreaBlock(target)) targets.add(target);
                            }
                }
            }

            Queue<Block> queue = new ArrayDeque<>();
            Set<Block> seen = new HashSet<>();
            queue.add(origin);
            int cap = Math.min(40, 8 + web * 10);
            while (!queue.isEmpty() && seen.size() < cap) {
                Block block = queue.poll();
                if (!seen.add(block) || block.getType() != veinType) continue;
                targets.add(block);
                for (org.bukkit.block.BlockFace face : new org.bukkit.block.BlockFace[]{
                        org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN,
                        org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH,
                        org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
                    Block next = block.getRelative(face);
                    if (!seen.contains(next) && next.getType() == veinType) queue.add(next);
                }
            }

            for (Block target : targets) {
                enchantments.breakWithCustomDrops(target, player, tool);
            }
        } finally {
            mining.remove(player.getUniqueId());
        }
    }

    private boolean isSafeAreaBlock(Block block) {
        Material type = block.getType();
        return !type.isAir() && !block.isLiquid() && type.getHardness() >= 0
                && type != Material.BEDROCK && type != Material.END_PORTAL_FRAME
                && type != Material.END_PORTAL && type != Material.NETHER_PORTAL
                && type != Material.REINFORCED_DEEPSLATE;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        ItemStack boots = player.getInventory().getBoots();
        if (boots == null) return;
        int jumper = enabled("jumper") ? level(boots, "jumper") : 0;
        if (jumper > 0 && event.getTo() != null) {
            if (player.isOnGround()) jumpBoosted.remove(player.getUniqueId());
            else if (event.getTo().getY() > event.getFrom().getY()
                    && player.getVelocity().getY() > 0.25 && jumpBoosted.add(player.getUniqueId())) {
                Vector v = player.getVelocity();
                v.setY(Math.max(v.getY(), 0.42 + jumper * 0.08));
                player.setVelocity(v);
            }
        }
        int lava = enabled("lavawalker") ? level(boots, "lavawalker") : 0;
        if (lava > 0 && player.getLocation().getBlock().getRelative(0, -1, 0).getType() == Material.LAVA) {
            Block block = player.getLocation().getBlock().getRelative(0, -1, 0);
            temporaryLava.putIfAbsent(block, Material.LAVA);
            block.setType(Material.OBSIDIAN, false);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (block.getType() == Material.OBSIDIAN && !block.getWorld().getPlayers().stream()
                        .anyMatch(p -> p.getLocation().getBlock().equals(block))) block.setType(Material.LAVA, false);
                temporaryLava.remove(block);
            }, 100L + lava * 40L);
        }
        int corkscrew = enabled("corkscrew") ? level(player.getInventory().getItemInMainHand(), "corkscrew") : 0;
        if (corkscrew > 0 && player.getInventory().getItemInMainHand().getType() == Material.MACE && player.getVelocity().getY() < 0)
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 30, 0, true, false, false));
    }
}
