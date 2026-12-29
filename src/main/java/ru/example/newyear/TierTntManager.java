package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.file.YamlConfiguration;

public final class TierTntManager implements Listener {
    private final NewYearPlugin plugin;
    private final NamespacedKey itemTierKey;
    private final NamespacedKey entityTierKey;
    private final Map<String, String> placedTnt = new HashMap<>();
    private final File placedTntFile;
    private final YamlConfiguration placedTntData;

    public TierTntManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.itemTierKey = new NamespacedKey(plugin, "tier_tnt_item");
        this.entityTierKey = new NamespacedKey(plugin, "tier_tnt_entity");
        this.placedTntFile = new File(plugin.getDataFolder(), "tier-tnt.yml");
        this.placedTntData = YamlConfiguration.loadConfiguration(placedTntFile);
        for (String encoded : placedTntData.getStringList("placed")) {
            String[] parts = encoded.split(",", 5);
            if (parts.length == 5 && (parts[4].equals("white") || parts[4].equals("black"))) {
                try {
                    UUID.fromString(parts[0]);
                    Integer.parseInt(parts[1]); Integer.parseInt(parts[2]); Integer.parseInt(parts[3]);
                    placedTnt.put(parts[0] + ":" + parts[1] + ":" + parts[2] + ":" + parts[3], parts[4]);
                } catch (IllegalArgumentException ignored) { }
            }
        }
    }

    public ItemStack createItem(String tier, int amount) {
        String normalized = tier == null ? "" : tier.toLowerCase(Locale.ROOT);
        if (!normalized.equals("white") && !normalized.equals("black")) return null;
        ItemStack item = new ItemStack(Material.TNT, Math.max(1, Math.min(64, amount)));
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(ru.example.newyear.util.ItemStyle.boldGradient(normalized.equals("white") ? "[★] TNT TIER WHITE" : "[★] TNT TIER BLACK", normalized.equals("white") ? 7 : 10));
        meta.setLore(normalized.equals("white")
                ? java.util.List.of("§7Особый динамит повышенной мощности.", "§eПоставьте и подожгите как обычный TNT.")
                : java.util.List.of("§7Мощнейший особый динамит.", "§cРазрушает даже обсидиан.", "§eПоставьте и подожгите как обычный TNT."));
        meta.getPersistentDataContainer().set(itemTierKey, PersistentDataType.STRING, normalized);
        item.setItemMeta(meta);
        return item;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() != Material.TNT) return;
        ItemMeta meta = event.getItemInHand().getItemMeta();
        if (meta == null) return;
        String tier = meta.getPersistentDataContainer().get(itemTierKey, PersistentDataType.STRING);
        if (tier != null) {
            placedTnt.put(key(event.getBlockPlaced()), tier);
            savePlacedTnt();
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (placedTnt.remove(key(event.getBlock())) != null) savePlacedTnt();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPrime(TNTPrimeEvent event) {
        String tier = placedTnt.remove(key(event.getBlock()));
        if (tier == null) return;
        event.setCancelled(true);
        Location location = event.getBlock().getLocation().add(0.5, 0.5, 0.5);
        event.getBlock().setType(Material.AIR, false);
        TNTPrimed primed = location.getWorld().spawn(location, TNTPrimed.class);
        primed.setFuseTicks(80);
        primed.getPersistentDataContainer().set(entityTierKey, PersistentDataType.STRING, tier);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTierExplosion(EntityExplodeEvent event) {
        if (!(event.getEntity() instanceof TNTPrimed primed)) return;
        String tier = primed.getPersistentDataContainer().get(entityTierKey, PersistentDataType.STRING);
        if (tier == null) return;

        // Re-run the explosion at the tier's power after removing the marker to avoid recursion.
        primed.getPersistentDataContainer().remove(entityTierKey);
        event.setCancelled(true);
        Location center = primed.getLocation().clone();
        World world = center.getWorld();
        // Vanilla TNT power is 4.0: white = 10x, black = 20x.
        float power = 40.0f;
        primed.remove();
        world.createExplosion(center, power, false, true);

        if (tier.equals("black")) {
            int radius = 8;
            int cx = center.getBlockX(), cy = center.getBlockY(), cz = center.getBlockZ();
            for (int x = -radius; x <= radius; x++) {
                for (int y = -radius; y <= radius; y++) {
                    for (int z = -radius; z <= radius; z++) {
                        if (x*x + y*y + z*z > radius*radius) continue;
                        Block block = world.getBlockAt(cx + x, cy + y, cz + z);
                        if (isBlackTntBreakable(block.getType())) {
                            Location dropAt = block.getLocation().add(0.5, 0.5, 0.5);
                            Material drop = block.getType();
                            block.setType(Material.AIR, false);
                            world.dropItemNaturally(dropAt, new ItemStack(drop));
                        }
                    }
                }
            }
        }
    }

    private boolean isBlackTntBreakable(Material material) {
        return material == Material.OBSIDIAN
                || material == Material.CRYING_OBSIDIAN
                || material == Material.RESPAWN_ANCHOR
                || material == Material.ENDER_CHEST
                || material == Material.ANCIENT_DEBRIS
                || material == Material.NETHERITE_BLOCK;
    }

    private void savePlacedTnt() {
        java.util.List<String> entries = new java.util.ArrayList<>();
        for (Map.Entry<String, String> entry : placedTnt.entrySet()) {
            String[] parts = entry.getKey().split(":", 4);
            if (parts.length == 4) entries.add(String.join(",", parts) + "," + entry.getValue());
        }
        placedTntData.set("placed", entries);
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            placedTntData.save(placedTntFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить особый TNT: " + ex.getMessage());
        }
    }

    private String key(Block block) {
        return block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }
}
