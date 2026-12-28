package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

public final class CampusManager implements Listener {
    private static final String QUEST_TITLE = "§bЗимний кампус — задания";
    private static final String SHOP_TITLE = "§bЗимний кампус — магазин";
    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final NamespacedKey npcKey;
    private final Map<Inventory, String> menus = new WeakHashMap<>();

    public CampusManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "campus.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
        this.npcKey = new NamespacedKey(plugin, "campus_npc");
    }

    public boolean isConfigured() {
        return data.contains("location.world") && Bukkit.getWorld(data.getString("location.world", "")) != null;
    }

    public void setLocation(Location location) {
        if (location == null || location.getWorld() == null) return;
        data.set("location.world", location.getWorld().getName());
        data.set("location.x", location.getX());
        data.set("location.y", location.getY());
        data.set("location.z", location.getZ());
        data.set("location.yaw", location.getYaw());
        data.set("location.pitch", location.getPitch());
        if (save()) spawnNpcs();
    }

    public void teleport(Player player) {
        Location location = getLocation();
        if (location == null) {
            player.sendMessage("§cКампус ещё не настроен. Администратор должен выполнить /ny admin campus set.");
            return;
        }
        player.teleport(location);
        player.sendMessage("§b✦ Добро пожаловать в Зимний кампус!");
    }

    private Location getLocation() {
        World world = Bukkit.getWorld(data.getString("location.world", ""));
        if (world == null || !data.contains("location.x")) return null;
        return new Location(world, data.getDouble("location.x"), data.getDouble("location.y"),
                data.getDouble("location.z"), (float) data.getDouble("location.yaw"),
                (float) data.getDouble("location.pitch"));
    }

    public void spawnNpcs() {
        Location base = getLocation();
        if (base == null) return;
        String[] ids = {"quest", "shop", "activities"};
        String[] names = {"§bСмотритель кампуса", "§6Зимний торговец", "§dОрганизатор игр"};
        Villager.Profession[] professions = {Villager.Profession.LIBRARIAN, Villager.Profession.WEAPONSMITH, Villager.Profession.CARTOGRAPHER};
        for (int i = 0; i < ids.length; i++) {
            String id = ids[i];
            UUID saved = null;
            try { saved = UUID.fromString(data.getString("npcs." + id, "")); } catch (IllegalArgumentException ignored) { }
            Entity existing = saved == null ? null : Bukkit.getEntity(saved);
            if (existing instanceof Villager villager && villager.isValid()) continue;
            Location at = base.clone().add((i - 1) * 2.0, 0, 2.0);
            Villager villager = (Villager) at.getWorld().spawnEntity(at, EntityType.VILLAGER);
            villager.setAI(false);
            villager.setInvulnerable(true);
            villager.setSilent(true);
            villager.setCollidable(false);
            villager.setPersistent(true);
            villager.setCustomName(names[i]);
            villager.setCustomNameVisible(true);
            villager.setProfession(professions[i]);
            villager.setVillagerLevel(5);
            villager.getPersistentDataContainer().set(npcKey, PersistentDataType.STRING, id);
            data.set("npcs." + id, villager.getUniqueId().toString());
        }
        save();
    }

    @EventHandler
    public void onNpcClick(PlayerInteractEntityEvent event) {
        String id = event.getRightClicked().getPersistentDataContainer().get(npcKey, PersistentDataType.STRING);
        if (id == null) return;
        event.setCancelled(true);
        switch (id) {
            case "quest" -> openQuest(event.getPlayer());
            case "shop" -> openShop(event.getPlayer());
            case "activities" -> {
                event.getPlayer().sendMessage("§bАктивности кампуса: §f/ny snow join §7— снежная арена; §f/ny event delay §7— расписание событий.");
            }
            default -> { }
        }
    }

    @EventHandler
    public void onMobKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || event.getEntity().getType() == EntityType.PLAYER) return;
        String today = LocalDate.now().toString();
        String base = "players." + killer.getUniqueId() + ".quest.";
        if (!today.equals(data.getString(base + "date", ""))) {
            data.set(base + "date", today);
            data.set(base + "kills", 0);
            data.set(base + "claimed", false);
        }
        data.set(base + "kills", Math.min(10, data.getInt(base + "kills") + 1));
        save();
    }

    private void openQuest(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, QUEST_TITLE);
        String base = "players." + player.getUniqueId() + ".quest.";
        int kills = LocalDate.now().toString().equals(data.getString(base + "date", "")) ? data.getInt(base + "kills") : 0;
        inv.setItem(11, button(Material.IRON_SWORD, "§eЕжедневная охота",
                "§7Убейте 10 враждебных мобов.", "§bПрогресс: " + kills + "/10"));
        inv.setItem(15, button(Material.CHEST, "§aПолучить награду",
                kills >= 10 ? "§eНажмите, чтобы получить 500 Снегокоинов и 250 XP пропуска." : "§cЗадание ещё не выполнено."));
        menus.put(inv, "quest");
        player.openInventory(inv);
    }

    private void openShop(Player player) {
        Inventory inv = Bukkit.createInventory(null, 27, SHOP_TITLE);
        inv.setItem(10, button(Material.GOLDEN_APPLE, "§6Золотые яблоки ×2", "§7Цена: 250 Снегокоинов"));
        inv.setItem(12, button(Material.DIAMOND, "§bАлмазы ×3", "§7Цена: 300 Снегокоинов"));
        inv.setItem(14, button(Material.ENDER_PEARL, "§5Эндер-жемчуги ×4", "§7Цена: 180 Снегокоинов"));
        inv.setItem(16, button(Material.EXPERIENCE_BOTTLE, "§aОпыт ×16", "§7Цена: 120 Снегокоинов"));
        menus.put(inv, "shop");
        player.openInventory(inv);
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (menus.containsKey(event.getView().getTopInventory())) event.setCancelled(true);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        Inventory inv = event.getView().getTopInventory();
        String type = menus.get(inv);
        if (type == null) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.getClickedInventory() != inv) return;
        if (type.equals("quest") && event.getRawSlot() == 15) {
            String base = "players." + player.getUniqueId() + ".quest.";
            int kills = LocalDate.now().toString().equals(data.getString(base + "date", "")) ? data.getInt(base + "kills") : 0;
            if (kills < 10 || data.getBoolean(base + "claimed", false)) {
                player.sendMessage("§cЗадание не выполнено или награда уже получена.");
                return;
            }
            if (!plugin.getSnowCoinManager().deposit(player.getUniqueId(), 500, "ежедневное задание кампуса")) {
                player.sendMessage("§cНе удалось сохранить награду. Попробуйте позже.");
                return;
            }
            data.set(base + "claimed", true);
            save();
            plugin.getNewYearPassManager().addXp(player, 250, "ежедневное задание кампуса");
            player.sendMessage("§aЗадание выполнено! +500 Снегокоинов.");
            openQuest(player);
            return;
        }
        if (type.equals("shop")) {
            Material material;
            int amount;
            long price;
            switch (event.getRawSlot()) {
                case 10 -> { material = Material.GOLDEN_APPLE; amount = 2; price = 250; }
                case 12 -> { material = Material.DIAMOND; amount = 3; price = 300; }
                case 14 -> { material = Material.ENDER_PEARL; amount = 4; price = 180; }
                case 16 -> { material = Material.EXPERIENCE_BOTTLE; amount = 16; price = 120; }
                default -> { return; }
            }
            if (!plugin.getSnowCoinManager().withdraw(player.getUniqueId(), price, "покупка в магазине кампуса")) {
                player.sendMessage("§cНедостаточно Снегокоинов или ошибка сохранения.");
                return;
            }
            ItemStack item = new ItemStack(material, amount);
            player.getInventory().addItem(item).values().forEach(left -> player.getWorld().dropItemNaturally(player.getLocation(), left));
            player.sendMessage("§aПокупка совершена!");
        }
    }

    private ItemStack button(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private boolean save() {
        try {
            if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
            data.save(file);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить campus.yml: " + ex.getMessage());
            return false;
        }
    }
}
