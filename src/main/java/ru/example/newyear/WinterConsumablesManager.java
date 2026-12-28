package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class WinterConsumablesManager implements Listener {
    public static final String ICE_TRAP = "ice_trap";
    public static final String NORTH_WIND = "north_wind_aura";
    public static final String SNOW_WALL = "snow_wall";

    private final NewYearPlugin plugin;
    private final NamespacedKey itemKey;
    private final Set<Location> temporaryWallBlocks = new HashSet<>();

    public WinterConsumablesManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.itemKey = new NamespacedKey(plugin, "winter_consumable");
    }

    public ItemStack createItem(String id) {
        Material material;
        String name;
        List<String> lore;
        switch (id.toLowerCase()) {
            case ICE_TRAP -> {
                material = Material.BLUE_ICE;
                name = "§b§lЛедяная ловушка";
                lore = List.of("§7Расходник • PvP-трапка", "§fПКМ — заключить противника в ледяную клетку", "§8Ледяная клетка существует 15 секунд");
            }
            case NORTH_WIND -> {
                material = Material.ECHO_SHARD;
                name = "§b§lАура северного ветра";
                lore = List.of("§7Расходник • Защитная аура", "§fПКМ — усилить себя и оттолкнуть врагов", "§8Скорость и сопротивление • 8 секунд");
            }
            case SNOW_WALL -> {
                material = Material.SNOW_BLOCK;
                name = "§f§lСнежная стена";
                lore = List.of("§7Расходник • Защитное сооружение", "§fПКМ — возвести стену перед собой", "§8Ширина 5 блоков • Высота 3 блока • 8 секунд");
            }
            default -> { return null; }
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.setDisplayName(name);
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id.toLowerCase());
        item.setItemMeta(meta);
        return item;
    }

    public boolean isConsumable(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(itemKey, PersistentDataType.STRING);
    }

    @EventHandler(ignoreCancelled = true)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction().name().startsWith("LEFT")) return;
        ItemStack held = event.getItem();
        if (!isConsumable(held)) return;
        String id = held.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (id == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        boolean used = switch (id) {
            case ICE_TRAP -> useIceTrap(player);
            case NORTH_WIND -> useNorthWind(player);
            case SNOW_WALL -> useSnowWall(player, held);
            default -> false;
        };
        if (!used) return;
        consume(player, held);
    }

    private boolean useIceTrap(Player player) {
        Location center = player.getLocation();
        int affected = 0;
        for (LivingEntity entity : center.getWorld().getNearbyLivingEntities(center, 5, 3, 5)) {
            if (entity == player || entity.isDead() || (!(entity instanceof Monster) && !(entity instanceof Player))) continue;
            entity.setFreezeTicks(Math.max(entity.getFreezeTicks(), 300));
            entity.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 300, 3, true, true, true));
            affected++;
        }
        center.getWorld().spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 90, 4, 1.2, 4, 0.08);
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_BREAK, 1.5f, 0.6f);
        player.sendMessage("§b❄ Ледяная ловушка сработала! §7Задето целей: §f" + affected);
        return true;
    }

    private boolean useNorthWind(Player player) {
        player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 160, 1, true, true, true));
        player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 160, 0, true, true, true));
        Location center = player.getLocation();
        for (LivingEntity entity : center.getWorld().getNearbyLivingEntities(center, 6, 3, 6)) {
            if (!(entity instanceof Monster) || entity.isDead()) continue;
            Vector push = entity.getLocation().toVector().subtract(center.toVector());
            if (push.lengthSquared() < 0.01) push = new Vector(0, 0.2, 1);
            push.normalize().multiply(1.45).setY(0.45);
            entity.setVelocity(push);
        }
        center.getWorld().spawnParticle(Particle.SWEEP_ATTACK, center.clone().add(0, 1, 0), 18, 2.5, 1, 2.5, 0.02);
        center.getWorld().spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 65, 2, 1, 2, 0.05);
        center.getWorld().playSound(center, Sound.ITEM_TRIDENT_RIPTIDE_1, 1.0f, 1.3f);
        player.sendMessage("§b❄ Аура северного ветра окружила вас!");
        return true;
    }

    private boolean useSnowWall(Player player, ItemStack held) {
        Vector facing = player.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() < 0.01) return false;
        facing.normalize();
        Vector side = new Vector(-facing.getZ(), 0, facing.getX());
        Location base = player.getLocation().add(facing.multiply(2.5)).getBlock().getLocation();
        List<Location> placed = new ArrayList<>();
        ItemStack blockItem = new ItemStack(Material.SNOW_BLOCK);
        for (int width = -2; width <= 2; width++) {
            for (int height = 0; height < 3; height++) {
                Block block = base.clone().add(side.getX() * width, height, side.getZ() * width).getBlock();
                if (!block.getType().isAir()) continue;
                BlockState previous = block.getState();
                BlockPlaceEvent placeEvent = new BlockPlaceEvent(block, previous, block.getRelative(0, -1, 0),
                        blockItem, player, true, EquipmentSlot.HAND);
                Bukkit.getPluginManager().callEvent(placeEvent);
                if (placeEvent.isCancelled()) continue;
                block.setType(Material.SNOW_BLOCK, false);
                placed.add(block.getLocation());
                temporaryWallBlocks.add(block.getLocation());
            }
        }
        if (placed.isEmpty()) {
            player.sendMessage("§cПеред вами нет места для снежной стены.");
            return false;
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            for (Location location : placed) {
                Block block = location.getBlock();
                temporaryWallBlocks.remove(location);
                if (block.getType() == Material.SNOW_BLOCK) block.setType(Material.AIR, false);
            }
        }, 160L);
        base.getWorld().spawnParticle(Particle.SNOWFLAKE, base.clone().add(0, 1, 0), 70, 2.5, 1.5, 0.5, 0.05);
        base.getWorld().playSound(base, Sound.BLOCK_SNOW_PLACE, 1.4f, 0.8f);
        player.sendMessage("§f❄ Снежная стена возведена на 8 секунд!");
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onTemporaryWallBreak(BlockBreakEvent event) {
        if (temporaryWallBlocks.contains(event.getBlock().getLocation())) event.setCancelled(true);
    }

    public void shutdown() {
        for (Location location : new HashSet<>(temporaryWallBlocks)) {
            Block block = location.getBlock();
            if (block.getType() == Material.SNOW_BLOCK) block.setType(Material.AIR, false);
        }
        temporaryWallBlocks.clear();
    }

    private void consume(Player player, ItemStack held) {
        if (held.getAmount() <= 1) player.getInventory().setItemInMainHand(null);
        else held.setAmount(held.getAmount() - 1);
        player.updateInventory();
    }
}
