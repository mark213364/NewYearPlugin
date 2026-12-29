package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import java.util.LinkedHashMap;
import java.util.Map;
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
    private final Map<Location, BlockState> iceTrapOriginals = new LinkedHashMap<>();
    private final Set<Location> iceTrapBlocks = new HashSet<>();
    private final Set<Location> iceTrapIceBlocks = new HashSet<>();
    private static final long CONSUMABLE_COOLDOWN_MILLIS = 30_000L;
    private final Map<java.util.UUID, Map<String, Long>> consumableCooldowns = new java.util.HashMap<>();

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
                material = Material.IRON_INGOT;
                name = "§b§l[★] Ледяная ловушка";
                lore = List.of("§7Расходник • PvP-трапка", "§fПКМ — заключить себя в ледяную клетку", "§8Ледяная клетка существует 15 секунд");
            }
            case NORTH_WIND -> {
                material = Material.ECHO_SHARD;
                name = "§b§l[★] Аура северного ветра";
                lore = List.of("§7Расходник • Защитная аура", "§fПКМ — усилить себя и оттолкнуть врагов", "§8Скорость и сопротивление • 8 секунд");
            }
            case SNOW_WALL -> {
                material = Material.SNOW_BLOCK;
                name = "§f§l[★] Снежная стена";
                lore = List.of("§7Расходник • Защитное сооружение", "§fВертикальная стена — 15 секунд", "§fГоризонтальная стена — 30 секунд");
            }
            default -> { return null; }
        }
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        meta.setDisplayName(ru.example.newyear.util.ItemStyle.boldGradient(name, id.hashCode()));
        meta.setLore(lore);
        meta.getPersistentDataContainer().set(itemKey, PersistentDataType.STRING, id.toLowerCase());
        item.setItemMeta(meta);
        return item;
    }

    public boolean isConsumable(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(itemKey, PersistentDataType.STRING);
    }

    @EventHandler(priority = org.bukkit.event.EventPriority.HIGHEST, ignoreCancelled = false)
    public void onUse(PlayerInteractEvent event) {
        EquipmentSlot hand = event.getHand();
        if (hand == null) return;
        // Если в основной руке тоже лежит расходник, приоритет отдаём ему,
        // чтобы одно нажатие не активировало сразу оба предмета.
        if (hand == EquipmentSlot.OFF_HAND) {
            ItemStack mainHand = event.getPlayer().getInventory().getItemInMainHand();
            if (isConsumable(mainHand) || plugin.getNewYearPassManager().isPremiumAccessItem(mainHand)) return;
        }
        // Расходники активируются как по воздуху, так и по блоку.
        // Отменяем взаимодействие до ванильной установки предмета (особенно снежного блока).
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        ItemStack held = event.getItem();
        if (held == null) return;
        Player player = event.getPlayer();

        // ПРЕМИУМ ДОСТУП — одноразовый расходник для активации премиум-ветки пропуска.
        if (plugin.getNewYearPassManager().isPremiumAccessItem(held)) {
            event.setCancelled(true);
            if (plugin.getNewYearPassManager().isPremium(player.getUniqueId())) {
                player.sendMessage("§eПремиум-доступ к пропуску уже активирован.");
                return;
            }
            plugin.getNewYearPassManager().setPremium(player.getUniqueId(), true);
            consume(player, held, hand);
            player.sendMessage("§6✦ §aПремиум-доступ к новогоднему пропуску активирован!");
            return;
        }

        if (!isConsumable(held)) return;
        String id = held.getItemMeta().getPersistentDataContainer().get(itemKey, PersistentDataType.STRING);
        if (id == null) return;
        event.setCancelled(true);
        long remaining = getCooldownRemaining(player, id);
        if (remaining > 0L) {
            player.sendMessage("§cПредмет перезаряжается! Подождите §f" + ((remaining + 999L) / 1000L) + " сек.");
            return;
        }
        boolean used = switch (id) {
            case ICE_TRAP -> useIceTrap(player);
            case NORTH_WIND -> useNorthWind(player);
            case SNOW_WALL -> useSnowWall(player, held, hand);
            default -> false;
        };
        if (!used) return;
        setCooldown(player, id);
        consume(player, held, hand);
    }


    private long getCooldownRemaining(Player player, String id) {
        Map<String, Long> playerCooldowns = consumableCooldowns.get(player.getUniqueId());
        if (playerCooldowns == null) return 0L;
        Long expiry = playerCooldowns.get(id);
        if (expiry == null) return 0L;
        long remaining = expiry - System.currentTimeMillis();
        if (remaining <= 0L) {
            playerCooldowns.remove(id);
            if (playerCooldowns.isEmpty()) consumableCooldowns.remove(player.getUniqueId());
            return 0L;
        }
        return remaining;
    }

    private void setCooldown(Player player, String id) {
        consumableCooldowns.computeIfAbsent(player.getUniqueId(), key -> new java.util.HashMap<>())
                .put(id, System.currentTimeMillis() + CONSUMABLE_COOLDOWN_MILLIS);
    }

    private boolean useIceTrap(Player player) {
        Location feet = player.getLocation().getBlock().getLocation();
        List<Location> placed = new ArrayList<>();
        List<Location> structure = new ArrayList<>();

        // Внутреннее пространство: 4x4 блока между стенами.
        // Наружный размер клетки — 6x6, стены высотой 3 блока (y=0..2).
        // Пол расположен на y=-1, потолок — на y=3.
        // В потолке оставляем четыре отверстия 1x1 по центру (2x2).
        for (int y = -1; y <= 3; y++) {
            for (int x = -3; x <= 2; x++) {
                for (int z = -3; z <= 2; z++) {
                    boolean wall = x == -3 || x == 2 || z == -3 || z == 2;
                    boolean floorOrRoof = y == -1 || y == 3;
                    if (!wall && !floorOrRoof) continue;

                    boolean ceilingOpening = y == 3
                            && (x == -1 || x == 0)
                            && (z == -1 || z == 0);
                    if (ceilingOpening) continue;

                    structure.add(feet.clone().add(x, y, z).getBlock().getLocation());
                }
            }
        }

        // Внутренность клетки тоже резервируем: очищаем случайно попавшие
        // туда блоки и запрещаем игрокам ставить/ломать блоки внутри.
        List<Location> interior = new ArrayList<>();
        for (int y = 0; y <= 2; y++) {
            for (int x = -2; x <= 1; x++) {
                for (int z = -2; z <= 1; z++) {
                    interior.add(feet.clone().add(x, y, z).getBlock().getLocation());
                }
            }
        }

        // Не допускаем наложения двух временных клеток.
        for (Location location : structure) {
            if (iceTrapBlocks.contains(location)) {
                player.sendMessage("§cЗдесь уже действует ледяная ловушка.");
                return false;
            }
        }
        for (Location location : interior) {
            if (iceTrapBlocks.contains(location)) {
                player.sendMessage("§cЗдесь уже действует ледяная ловушка.");
                return false;
            }
        }

        for (Location location : structure) {
            Block block = location.getBlock();
            iceTrapOriginals.put(location, block.getState());
            iceTrapBlocks.add(location);
            iceTrapIceBlocks.add(location);
            block.setType(Material.BLUE_ICE, false);
            placed.add(location);
        }
        for (Location location : interior) {
            Block block = location.getBlock();
            iceTrapOriginals.put(location, block.getState());
            iceTrapBlocks.add(location);
            if (!block.getType().isAir()) block.setType(Material.AIR, false);
            placed.add(location);
        }

        Location center = player.getLocation();
        center.getWorld().spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 140, 1.8, 1.5, 1.8, 0.06);
        center.getWorld().playSound(center, Sound.BLOCK_GLASS_PLACE, 1.5f, 0.65f);
        player.sendMessage("§b❄ Ледяная ловушка установлена на 15 секунд!");

        Bukkit.getScheduler().runTaskLater(plugin, () -> restoreIceTrap(placed), 300L);
        return true;
    }

    private void restoreIceTrap(List<Location> locations) {
        for (Location location : locations) {
            BlockState original = iceTrapOriginals.remove(location);
            iceTrapBlocks.remove(location);
            if (original == null) continue;
            Block current = location.getBlock();
            // Стенки восстанавливаем только если на месте ещё наша синяя льдина;
            // внутренние клетки — только если они всё ещё пустые.
            if (iceTrapIceBlocks.remove(location)) {
                if (current.getType() == Material.BLUE_ICE) original.update(true, false);
            } else if (current.getType().isAir()) {
                original.update(true, false);
            }
        }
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

    private boolean useSnowWall(Player player, ItemStack held, EquipmentSlot hand) {
        Location playerLocation = player.getLocation();
        Vector look = playerLocation.getDirection().normalize();
        boolean horizontal = Math.abs(look.getY()) >= 0.55;
        boolean floor = horizontal && look.getY() < 0;

        List<Location> targets = new ArrayList<>();
        Location center;

        if (horizontal) {
            // При взгляде вниз стена ложится на пол, при взгляде вверх — под потолок.
            center = playerLocation.clone().add(look.clone().multiply(3.0));
            int planeY = floor
                    ? playerLocation.getBlockY() - 1
                    : playerLocation.getBlockY() + 3;
            int centerX = center.getBlockX();
            int centerZ = center.getBlockZ();
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    targets.add(new Location(player.getWorld(), centerX + x, planeY, centerZ + z));
                }
            }
        } else {
            // Вертикальная стена: 5 блоков в ширину и 3 в высоту.
            Vector forward = new Vector(look.getX(), 0, look.getZ());
            if (forward.lengthSquared() < 0.001) {
                forward = new Vector(0, 0, 1);
            }
            forward.normalize();
            Vector side = new Vector(-forward.getZ(), 0, forward.getX());
            center = playerLocation.clone().add(forward.multiply(3.0));
            Location base = center.getBlock().getLocation();
            for (int width = -2; width <= 2; width++) {
                for (int height = 0; height < 3; height++) {
                    targets.add(base.clone().add(side.getX() * width, height, side.getZ() * width).getBlock().getLocation());
                }
            }
        }

        List<Location> placed = new ArrayList<>();
        ItemStack blockItem = new ItemStack(Material.SNOW_BLOCK);
        for (Location target : targets) {
            Block block = target.getBlock();
            if (!block.getType().isAir()) continue;

            BlockState previous = block.getState();
            BlockPlaceEvent placeEvent = new BlockPlaceEvent(block, previous, block.getRelative(0, -1, 0),
                    blockItem, player, true, hand);
            Bukkit.getPluginManager().callEvent(placeEvent);
            if (placeEvent.isCancelled()) continue;

            block.setType(Material.SNOW_BLOCK, false);
            Location placedLocation = block.getLocation();
            placed.add(placedLocation);
            temporaryWallBlocks.add(placedLocation);
        }

        if (placed.isEmpty()) {
            player.sendMessage("§cРядом нет свободного места для снежной стены.");
            return false;
        }

        Location effectCenter = placed.get(placed.size() / 2).clone().add(0.5, 0.5, 0.5);
        effectCenter.getWorld().spawnParticle(Particle.SNOWFLAKE, effectCenter, horizontal ? 110 : 85,
                2.2, horizontal ? 0.35 : 1.4, 2.2, 0.08);
        effectCenter.getWorld().spawnParticle(Particle.CLOUD, effectCenter, 24, 1.5, 0.8, 1.5, 0.04);
        effectCenter.getWorld().playSound(effectCenter, Sound.BLOCK_SNOW_PLACE, 1.5f, horizontal ? 1.15f : 0.85f);

        long lifetime = horizontal ? 600L : 300L;
        player.sendMessage(horizontal
                ? "§f❄ Горизонтальная снежная стена установлена на 30 секунд!"
                : "§f❄ Вертикальная снежная стена установлена на 15 секунд!");

        // Исчезновение волной: блоки пропадают по очереди с облачком снежной крошки.
        for (int i = 0; i < placed.size(); i++) {
            Location location = placed.get(i);
            long delay = lifetime + (i / 5L);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Block block = location.getBlock();
                temporaryWallBlocks.remove(location);
                if (block.getType() != Material.SNOW_BLOCK) return;
                Location particlePoint = location.clone().add(0.5, 0.5, 0.5);
                particlePoint.getWorld().spawnParticle(Particle.BLOCK, particlePoint, 10,
                        0.22, 0.22, 0.22, 0.12, Material.SNOW_BLOCK.createBlockData());
                particlePoint.getWorld().spawnParticle(Particle.SNOWFLAKE, particlePoint, 7,
                        0.28, 0.28, 0.28, 0.035);
                particlePoint.getWorld().spawnParticle(Particle.CLOUD, particlePoint, 3,
                        0.18, 0.18, 0.18, 0.025);
                block.setType(Material.AIR, false);
                particlePoint.getWorld().playSound(particlePoint, Sound.BLOCK_SNOW_BREAK, 0.35f, 1.25f);
            }, delay);
        }
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onTemporaryWallBreak(BlockBreakEvent event) {
        Location location = event.getBlock().getLocation();
        if (temporaryWallBlocks.contains(location) || iceTrapBlocks.contains(location)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTemporaryStructurePlace(BlockPlaceEvent event) {
        if (iceTrapBlocks.contains(event.getBlock().getLocation())) event.setCancelled(true);
    }

    public void shutdown() {
        restoreIceTrap(new ArrayList<>(iceTrapOriginals.keySet()));
        iceTrapOriginals.clear();
        iceTrapBlocks.clear();
        iceTrapIceBlocks.clear();
        for (Location location : new HashSet<>(temporaryWallBlocks)) {
            Block block = location.getBlock();
            if (block.getType() == Material.SNOW_BLOCK) block.setType(Material.AIR, false);
        }
        temporaryWallBlocks.clear();
    }

    private void consume(Player player, ItemStack held, EquipmentSlot hand) {
        if (held.getAmount() <= 1) {
            if (hand == EquipmentSlot.OFF_HAND) player.getInventory().setItemInOffHand(null);
            else player.getInventory().setItemInMainHand(null);
        } else {
            held.setAmount(held.getAmount() - 1);
        }
        player.updateInventory();
    }
}
