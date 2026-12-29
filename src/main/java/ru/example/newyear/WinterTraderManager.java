package ru.example.newyear;

import ru.example.newyear.util.GuiStyle;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

public final class WinterTraderManager implements Listener {
    private static final String TITLE = "§b❄ Зимний торговец";
    private static final int[] OFFER_SLOTS = {10, 11, 12, 13, 14, 15, 16, 19, 20, 21, 22, 23};
    private final NewYearPlugin plugin;
    private final NamespacedKey traderKey;
    private final NamespacedKey traderSpawnedAtKey;
    private final List<Villager> activeTraders = new ArrayList<>();
    private BukkitTask spawnTask;
    private BukkitTask expiryTask;
    // Один и тот же ассортимент используется при каждом открытии лавки текущего торговца.
    private List<Offer> activeOffers;

    private record Offer(Supplier<ItemStack> item, long price) { }

    private static final class TraderHolder implements InventoryHolder {
        private final Inventory inventory;
        private final Map<Integer, Offer> offers = new HashMap<>();
        private TraderHolder() { inventory = Bukkit.createInventory(this, 54, TITLE); }
        @Override public Inventory getInventory() { return inventory; }
    }

    public WinterTraderManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.traderKey = new NamespacedKey(plugin, "winter_trader");
        this.traderSpawnedAtKey = new NamespacedKey(plugin, "winter_trader_spawned_at");
    }

    public void start() {
        if (spawnTask != null) spawnTask.cancel();
        spawnTask = null;
        if (!plugin.getConfigManager().getSettings().getBoolean("winter-trader.enabled", true)) {
            removeActiveTrader();
            return;
        }
        restoreExistingTraders();
        if (activeTraders.stream().anyMatch(Villager::isValid)) {
            scheduleNext();
            return;
        }
        long delay = randomIntervalTicks();
        spawnTask = Bukkit.getScheduler().runTaskLater(plugin, this::spawnTrader, delay);
    }

    private void restoreExistingTraders() {
        long now = System.currentTimeMillis();
        long lifetimeMillis = Math.max(1L,
                plugin.getConfigManager().getSettings().getLong("winter-trader.lifetime-minutes", 15L)) * 60_000L;
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof Villager villager)
                        || !villager.getPersistentDataContainer().has(traderKey, PersistentDataType.BYTE)) continue;
                long spawnedAt = villager.getPersistentDataContainer().getOrDefault(
                        traderSpawnedAtKey, PersistentDataType.LONG, now);
                if (spawnedAt <= 0L) spawnedAt = now;
                villager.getPersistentDataContainer().set(traderSpawnedAtKey, PersistentDataType.LONG, spawnedAt);
                long remaining = spawnedAt + lifetimeMillis - now;
                if (remaining <= 0L) {
                    villager.remove();
                    continue;
                }
                if (!activeTraders.contains(villager)) activeTraders.add(villager);
        if (activeOffers == null) rollActiveOffers();
                if (expiryTask == null) {
                    Villager restored = villager;
                    expiryTask = Bukkit.getScheduler().runTaskLater(plugin,
                            () -> removeTrader(restored, true), Math.max(1L, remaining / 50L));
                }
            }
        }
    }

    private long randomIntervalTicks() {
        var settings = plugin.getConfigManager().getSettings();
        int min = Math.max(5, settings.getInt("winter-trader.interval-minutes", 45));
        int max = Math.max(min, settings.getInt("winter-trader.interval-max-minutes", 75));
        return ThreadLocalRandom.current().nextLong(min, (long) max + 1L) * 60L * 20L;
    }

    private void scheduleNext() {
        if (!plugin.getConfigManager().getSettings().getBoolean("winter-trader.enabled", true)) return;
        spawnTask = Bukkit.getScheduler().runTaskLater(plugin, this::spawnTrader, randomIntervalTicks());
    }

    public boolean spawnNow() {
        if (activeTraders.stream().anyMatch(Villager::isValid)) return false;
        if (spawnTask != null) spawnTask.cancel();
        spawnTask = null;
        spawnTrader();
        return activeTraders.stream().anyMatch(Villager::isValid);
    }

    public Location getActiveLocation() {
        return activeTraders.stream().filter(Villager::isValid).findFirst()
                .map(villager -> villager.getLocation().clone()).orElse(null);
    }

    public boolean removeActiveTrader() {
        if (expiryTask != null) expiryTask.cancel();
        expiryTask = null;
        boolean removed = false;
        activeOffers = null;
        for (Villager villager : new ArrayList<>(activeTraders)) {
            if (villager.isValid()) {
                removeTrader(villager, true);
                removed = true;
            } else {
                activeTraders.remove(villager);
            }
        }
        return removed;
    }

    private void spawnTrader() {
        Location location = findSpawnLocation();
        if (location == null) {
            plugin.getLogger().info("Зимний торговец не найдено безопасное место; повторная попытка позже.");
            scheduleNext();
            return;
        }
        Villager villager = (Villager) location.getWorld().spawnEntity(location, EntityType.VILLAGER);
        villager.setCustomName("§b❄ §fЗимний торговец §b❄");
        villager.setCustomNameVisible(true);
        villager.setProfession(Villager.Profession.TOOLSMITH);
        villager.setVillagerLevel(5);
        villager.setAI(false);
        villager.setInvulnerable(true);
        villager.setSilent(true);
        villager.setPersistent(true);
        villager.setRemoveWhenFarAway(false);
        villager.getPersistentDataContainer().set(traderKey, PersistentDataType.BYTE, (byte) 1);
        villager.getPersistentDataContainer().set(traderSpawnedAtKey, PersistentDataType.LONG, System.currentTimeMillis());
        activeTraders.add(villager);
        rollActiveOffers();

        Bukkit.broadcastMessage("§b❄ §fВ мире появился §bЗимний торговец§f! Координаты: §e" + location.getWorld().getName() + " " + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ());
        long lifetime = Math.max(1, plugin.getConfigManager().getSettings().getLong("winter-trader.lifetime-minutes", 15));
        expiryTask = Bukkit.getScheduler().runTaskLater(plugin, () -> removeTrader(villager, true), lifetime * 60L * 20L);
        scheduleNext();
    }

    private Location findSpawnLocation() {
        var settings = plugin.getConfigManager().getSettings();
        int minRadius = Math.max(0, settings.getInt("winter-trader.min-radius", 150));
        int maxRadius = Math.max(minRadius + 1, settings.getInt("winter-trader.max-radius", 1200));
        List<Chunk> chunks = new ArrayList<>();
        List<Chunk> fallbackChunks = new ArrayList<>();
        for (World world : Bukkit.getWorlds()) {
            if (world.getEnvironment() != World.Environment.NORMAL) continue;
            Location spawn = world.getSpawnLocation();
            for (Chunk chunk : world.getLoadedChunks()) {
                int x = (chunk.getX() << 4) + 8;
                int z = (chunk.getZ() << 4) + 8;
                long dx = (long) x - spawn.getBlockX(), dz = (long) z - spawn.getBlockZ();
                long distance = dx * dx + dz * dz;
                fallbackChunks.add(chunk);
                if (distance >= (long) minRadius * minRadius
                        && distance <= (long) maxRadius * maxRadius) chunks.add(chunk);
            }
        }
        // Если в заданном кольце нет загруженных чанков, ищем во всех загруженных
        // чанках в пределах максимального радиуса — команда /spawn не должна быть бесполезной.
        if (chunks.isEmpty()) chunks.addAll(fallbackChunks);
        Collections.shuffle(chunks);
        for (Chunk chunk : chunks) {
            for (int attempt = 0; attempt < 8; attempt++) {
                int x = (chunk.getX() << 4) + ThreadLocalRandom.current().nextInt(16);
                int z = (chunk.getZ() << 4) + ThreadLocalRandom.current().nextInt(16);
                var ground = chunk.getWorld().getHighestBlockAt(x, z);
                while (ground.getType() == Material.SNOW) ground = ground.getRelative(0, -1, 0);
                Location loc = ground.getLocation().add(0.5, 1, 0.5);
                Material type = ground.getType();
                if (!type.isSolid() || ground.isLiquid() || type.name().contains("LEAVES")
                        || type.name().contains("ICE") || type.name().contains("CACTUS")
                        || (!loc.getBlock().isEmpty() && loc.getBlock().getType() != Material.SNOW) || !loc.clone().add(0, 1, 0).getBlock().isEmpty()
                        || !loc.getWorld().getWorldBorder().isInside(loc)) continue;
                return loc;
            }
        }
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onTraderInteract(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Villager villager)
                || !villager.getPersistentDataContainer().has(traderKey, PersistentDataType.BYTE)) return;
        event.setCancelled(true);
        event.getPlayer().openInventory(createShop());
    }

    private void rollActiveOffers() {
        List<Offer> stock = createStock();
        Collections.shuffle(stock);
        int count = ThreadLocalRandom.current().nextInt(10, 13);
        activeOffers = new ArrayList<>(stock.subList(0, Math.min(count, stock.size())));
    }

    private Inventory createShop() {
        if (activeOffers == null) rollActiveOffers();
        TraderHolder holder = new TraderHolder();
        GuiStyle.fill(holder.inventory);
        List<Offer> stock = activeOffers;
        int count = stock.size();
        for (int i = 0; i < count; i++) {
            int slot = OFFER_SLOTS[i];
            Offer offer = stock.get(i);
            holder.offers.put(slot, offer);
            ItemStack display = offer.item().get();
            ItemMeta meta = display.getItemMeta();
            if (meta != null) {
                List<String> lore = meta.hasLore() ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
                lore.add("§8");
                lore.add("§bЦена: §f" + String.format("%,d", offer.price()) + " ❄ Снегокоинов");
                lore.add("§eНажмите, чтобы купить");
                meta.setLore(lore);
                display.setItemMeta(meta);
            }
            holder.inventory.setItem(slot, display);
        }
        ItemStack info = new ItemStack(Material.PACKED_ICE);
        ItemMeta infoMeta = info.getItemMeta();
        infoMeta.setDisplayName("§b§lЗимняя лавка");
        infoMeta.setLore(List.of("§7Ассортимент меняется при каждом", "§7появлении торговца.", "§7Всего предложений: §f" + count,
                "§8", "§7Цены: §f10 000 — 1 000 000 ❄"));
        info.setItemMeta(infoMeta);
        holder.inventory.setItem(4, info);
        return holder.inventory;
    }

    private List<Offer> createStock() {
        List<Offer> stock = new ArrayList<>();
        add(stock, () -> plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.ICE_TRAP), 95_000);
        add(stock, () -> plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.NORTH_WIND), 125_000);
        add(stock, () -> plugin.getWinterConsumablesManager().createItem(WinterConsumablesManager.SNOW_WALL), 110_000);
        add(stock, () -> plugin.getPotionManager().createPotion("firecracker"), 75_000);
        add(stock, () -> plugin.getPotionManager().createPotion("paladin"), 180_000);
        add(stock, () -> plugin.getPotionManager().createPotion("anger"), 90_000);
        add(stock, () -> plugin.getPotionManager().createPotion("holy_water"), 85_000);
        add(stock, () -> plugin.getPotionManager().createPotion("assassin"), 150_000);
        add(stock, () -> plugin.getPotionManager().createPotion("ramashin"), 65_000);
        add(stock, () -> plugin.getPotionManager().createPotion("sleeping"), 55_000);
        add(stock, () -> new ItemStack(Material.NETHERITE_INGOT, 4), 240_000);
        add(stock, () -> new ItemStack(Material.NETHERITE_BLOCK), 650_000);
        add(stock, () -> new ItemStack(Material.ENCHANTED_GOLDEN_APPLE, 3), 210_000);
        add(stock, () -> new ItemStack(Material.TOTEM_OF_UNDYING, 2), 175_000);
        add(stock, () -> new ItemStack(Material.ELYTRA), 800_000);
        add(stock, () -> new ItemStack(Material.SHULKER_SHELL, 8), 135_000);
        add(stock, () -> new ItemStack(Material.DIAMOND_BLOCK, 8), 160_000);
        add(stock, () -> new ItemStack(Material.SPAWNER), 1_000_000);
        for (String id : List.of("athena", "abanta", "skifa", "iaso", "epiona", "sorana", "filona",
                "panakeia", "magma", "theurgy", "healer", "manes", "krait", "hephaestus",
                "fugu", "aegis", "dionysus", "hauberka", "cobra", "crusher")) {
            add(stock, () -> plugin.getArtifactManager().createItem(id), 280_000);
        }
        return stock;
    }

    private void add(List<Offer> stock, Supplier<ItemStack> supplier, long price) {
        stock.add(new Offer(supplier, Math.max(10_000L, Math.min(1_000_000L, price))));
    }

    @EventHandler(ignoreCancelled = true)
    public void onShopClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof TraderHolder holder)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() != holder.inventory || !(event.getWhoClicked() instanceof Player player)) return;
        Offer offer = holder.offers.get(event.getSlot());
        if (offer == null) return;
        ItemStack item = offer.item().get();
        if (item == null || item.getType() == Material.AIR || item.getType() == Material.BARRIER) {
            player.sendMessage("§cЭтот товар сейчас недоступен.");
            return;
        }
        Inventory simulated = Bukkit.createInventory(null, 36);
        simulated.setStorageContents(player.getInventory().getStorageContents());
        Map<Integer, ItemStack> leftovers = simulated.addItem(item.clone());
        if (!leftovers.isEmpty()) {
            player.sendMessage("§cОсвободите место в инвентаре.");
            return;
        }
        if (!plugin.getSnowCoinManager().withdraw(player.getUniqueId(), offer.price(), "покупка у зимнего торговца")) {
            player.sendMessage("§cНедостаточно Снегокоинов или не удалось сохранить баланс.");
            return;
        }
        player.getInventory().addItem(item);
        player.sendMessage("§b❄ §fПокупка совершена за §b" + String.format("%,d", offer.price()) + " Снегокоинов§f!");
        player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_VILLAGER_YES, 1f, 1.2f);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShopDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof TraderHolder) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTraderDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Villager villager
                && villager.getPersistentDataContainer().has(traderKey, PersistentDataType.BYTE)) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onTraderTarget(EntityTargetEvent event) {
        if (event.getTarget() instanceof Villager villager
                && villager.getPersistentDataContainer().has(traderKey, PersistentDataType.BYTE)) event.setCancelled(true);
    }

    private void removeTrader(Entity entity, boolean announce) {
        if (entity == null || !entity.isValid()) return;
        entity.remove();
        activeTraders.remove(entity);
        if (activeTraders.stream().noneMatch(Villager::isValid)) activeOffers = null;
        if (announce) Bukkit.broadcastMessage("§7❄ Зимний торговец покинул мир.");
    }

    public void shutdown() {
        if (spawnTask != null) spawnTask.cancel();
        if (expiryTask != null) expiryTask.cancel();
        for (Villager villager : new ArrayList<>(activeTraders)) removeTrader(villager, false);
        activeTraders.clear();
    }
}
