package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class PlayerUtilityManager implements Listener, CommandExecutor, TabCompleter {
    private static final int PAGE_SIZE = 54;
    private static final int INITIAL_SLOTS = 27;
    private static final int MAX_SLOTS = 54;
    private static final int EXPANSION_STEP = 9;
    private static final long[] EXPANSION_COSTS = {10_000L, 25_000L, 50_000L};
    private static final int MAX_HOMES = 3;

    private final NewYearPlugin plugin;
    private final File file;
    private final YamlConfiguration data;
    private final Map<Inventory, EnderSession> sessions = new HashMap<>();

    private record EnderSession(UUID owner, int page, int unlockedOnPage) { }

    public PlayerUtilityManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "player-utilities.yml");
        this.data = YamlConfiguration.loadConfiguration(file);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cЭта команда доступна только игрокам.");
            return true;
        }

        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "ec" -> handleEnderChest(player, args);
            case "sethome" -> setHome(player, args.length > 0 ? args[0] : "home");
            case "home" -> teleportHome(player, args.length > 0 ? args[0] : "home");
            case "delhome" -> deleteHome(player, args.length > 0 ? args[0] : "home");
            default -> { return false; }
        }
        return true;
    }

    private void handleEnderChest(Player player, String[] args) {
        if (args.length > 0 && args[0].equalsIgnoreCase("expand")) {
            expandEnderChest(player);
            return;
        }
        int page = 1;
        if (args.length > 0) {
            try {
                page = Integer.parseInt(args[0]);
            } catch (NumberFormatException ex) {
                player.sendMessage("§eИспользование: /ec [страница] или /ec expand");
                return;
            }
        }
        openEnderChest(player, page);
    }

    private int getUnlockedSlots(UUID uuid) {
        return Math.max(INITIAL_SLOTS, Math.min(MAX_SLOTS,
                data.getInt("ender-chests." + uuid + ".slots", INITIAL_SLOTS)));
    }

    private void expandEnderChest(Player player) {
        UUID uuid = player.getUniqueId();
        int unlocked = getUnlockedSlots(uuid);
        if (unlocked >= MAX_SLOTS) {
            player.sendMessage("§aВаш эндер-сундук уже расширен до максимума — 54 слота.");
            return;
        }
        int expansions = (unlocked - INITIAL_SLOTS) / EXPANSION_STEP;
        long cost = EXPANSION_COSTS[Math.min(expansions, EXPANSION_COSTS.length - 1)];
        if (plugin.getSnowCoinManager().getBalance(uuid) < cost) {
            player.sendMessage("§cНедостаточно Снегокоинов. Нужно §b" + format(cost) + " ❄§c.");
            return;
        }
        if (!plugin.getSnowCoinManager().withdraw(uuid, cost, "расширение эндер-сундука")) {
            player.sendMessage("§cНе удалось списать Снегокоины. Попробуйте ещё раз.");
            return;
        }
        int next = Math.min(MAX_SLOTS, unlocked + EXPANSION_STEP);
        data.set("ender-chests." + uuid + ".slots", next);
        if (!save()) {
            data.set("ender-chests." + uuid + ".slots", unlocked);
            plugin.getSnowCoinManager().deposit(uuid, cost, "возврат за неудачное расширение эндер-сундука");
            player.sendMessage("§cНе удалось сохранить расширение. Снегокоины возвращены.");
            return;
        }
        player.sendMessage("§a✦ Эндер-сундук расширен: §f" + unlocked + " §7→ §b" + next + " слотов§a.");
        if (next < MAX_SLOTS) player.sendMessage("§7Следующее расширение: §e" + format(EXPANSION_COSTS[expansions + 1]) + " Снегокоинов§7.");
    }

    private void openEnderChest(Player player, int page) {
        int unlocked = getUnlockedSlots(player.getUniqueId());
        int pageCount = (unlocked + PAGE_SIZE - 1) / PAGE_SIZE;
        if (page < 1 || page > pageCount) {
            player.sendMessage("§cТакой страницы нет. Доступно страниц: §e" + pageCount + "§c.");
            return;
        }
        int pageStart = (page - 1) * PAGE_SIZE;
        int available = Math.min(PAGE_SIZE, unlocked - pageStart);
        Inventory inventory = Bukkit.createInventory(null, PAGE_SIZE,
                "§3❄ Эндер-сундук §8· §f" + page + "/" + pageCount);
        String root = "ender-chests." + player.getUniqueId() + ".items.";
        for (int slot = 0; slot < PAGE_SIZE; slot++) {
            int absoluteSlot = pageStart + slot;
            if (slot < available) {
                ItemStack item = data.getItemStack(root + absoluteSlot);
                if (item != null && !item.getType().isAir()) inventory.setItem(slot, item.clone());
            } else {
                inventory.setItem(slot, lockedSlot());
            }
        }
        sessions.put(inventory, new EnderSession(player.getUniqueId(), page, available));
        player.openInventory(inventory);
        player.sendMessage("§7Доступно §f" + unlocked + "§7/54 слотов. §8/ec expand §7— открыть ещё 9 слотов.");
    }

    private ItemStack lockedSlot() {
        ItemStack item = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§8✖ §7Слот закрыт");
            meta.setLore(List.of("§7Откройте дополнительные слоты", "§7командой §b/ec expand§7."));
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onEnderClick(InventoryClickEvent event) {
        EnderSession session = sessions.get(event.getView().getTopInventory());
        if (session == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= session.unlockedOnPage()) event.setCancelled(true);
    }

    @EventHandler
    public void onEnderDrag(InventoryDragEvent event) {
        EnderSession session = sessions.get(event.getView().getTopInventory());
        if (session == null) return;
        for (int rawSlot : event.getRawSlots()) {
            if (rawSlot < PAGE_SIZE && rawSlot >= session.unlockedOnPage()) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onEnderClose(InventoryCloseEvent event) {
        EnderSession session = sessions.remove(event.getInventory());
        if (session != null) saveEnderInventory(event.getInventory(), session);
    }

    private void saveEnderInventory(Inventory inventory, EnderSession session) {
        String root = "ender-chests." + session.owner() + ".items.";
        int pageStart = (session.page() - 1) * PAGE_SIZE;
        for (int slot = 0; slot < session.unlockedOnPage(); slot++) {
            ItemStack item = inventory.getItem(slot);
            data.set(root + (pageStart + slot), item == null || item.getType().isAir() ? null : item.clone());
        }
        save();
    }

    private void setHome(Player player, String rawName) {
        String name = normalizeHomeName(rawName);
        if (name == null) {
            player.sendMessage("§cНазвание дома: 1–16 символов (латиница, цифры, _ или -).");
            return;
        }
        String root = "homes." + player.getUniqueId() + ".";
        Set<String> homes = getHomeNames(player.getUniqueId());
        if (!homes.contains(name) && homes.size() >= MAX_HOMES) {
            player.sendMessage("§cМожно сохранить не больше " + MAX_HOMES + " домов.");
            player.sendMessage("§7Удалите один из них: §e/delhome <название>");
            return;
        }
        Location location = player.getLocation();
        String path = root + name + ".";
        data.set(path + "world", location.getWorld().getName());
        data.set(path + "x", location.getX());
        data.set(path + "y", location.getY());
        data.set(path + "z", location.getZ());
        data.set(path + "yaw", location.getYaw());
        data.set(path + "pitch", location.getPitch());
        if (save()) player.sendMessage("§a⌂ Дом §f" + name + " §aсохранён. §7(/home " + name + ")");
        else player.sendMessage("§cНе удалось сохранить точку дома.");
    }

    private void teleportHome(Player player, String rawName) {
        String name = normalizeHomeName(rawName);
        if (name == null) {
            player.sendMessage("§cНекорректное название дома.");
            return;
        }
        String path = "homes." + player.getUniqueId() + "." + name + ".";
        if (!data.contains(path + "world")) {
            Set<String> homes = getHomeNames(player.getUniqueId());
            if (homes.isEmpty()) player.sendMessage("§cУ вас пока нет сохранённых домов. Используйте §e/sethome§c.");
            else player.sendMessage("§cДом §f" + name + " §cне найден. Ваши дома: §e" + String.join(", ", homes));
            return;
        }
        World world = Bukkit.getWorld(data.getString(path + "world", ""));
        if (world == null) {
            player.sendMessage("§cМир дома сейчас недоступен.");
            return;
        }
        Location location = new Location(world, data.getDouble(path + "x"), data.getDouble(path + "y"),
                data.getDouble(path + "z"), (float) data.getDouble(path + "yaw"),
                (float) data.getDouble(path + "pitch"));
        if (player.teleport(location)) player.sendMessage("§a⌂ Вы телепортированы домой: §f" + name + "§a.");
        else player.sendMessage("§cНе удалось телепортироваться домой.");
    }

    private void deleteHome(Player player, String rawName) {
        String name = normalizeHomeName(rawName);
        if (name == null) {
            player.sendMessage("§cНекорректное название дома.");
            return;
        }
        String path = "homes." + player.getUniqueId() + "." + name;
        if (!data.contains(path)) {
            player.sendMessage("§cДом §f" + name + " §cне найден.");
            return;
        }
        data.set(path, null);
        if (save()) player.sendMessage("§a⌂ Дом §f" + name + " §aудалён.");
        else player.sendMessage("§cНе удалось удалить дом.");
    }

    private Set<String> getHomeNames(UUID uuid) {
        var section = data.getConfigurationSection("homes." + uuid);
        if (section == null) return Set.of();
        return new LinkedHashSet<>(section.getKeys(false));
    }

    private String normalizeHomeName(String rawName) {
        if (rawName == null || !rawName.matches("[A-Za-z0-9_-]{1,16}")) return null;
        return rawName.toLowerCase(Locale.ROOT);
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("ec")) {
            if (args.length == 1) {
                suggestions.add("expand");
                suggestions.add("1");
                if (sender instanceof Player player && getUnlockedSlots(player.getUniqueId()) > PAGE_SIZE) suggestions.add("2");
            }
        } else if (sender instanceof Player player && args.length == 1) {
            suggestions.addAll(getHomeNames(player.getUniqueId()));
        }
        String prefix = args.length == 0 ? "" : args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(prefix)).toList();
    }

    public void saveAll() {
        for (Map.Entry<Inventory, EnderSession> entry : new ArrayList<>(sessions.entrySet())) {
            saveEnderInventory(entry.getKey(), entry.getValue());
        }
        save();
    }

    private String format(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    private boolean save() {
        File temp = new File(file.getParentFile(), file.getName() + ".tmp");
        try {
            Files.createDirectories(file.getParentFile().toPath());
            data.save(temp);
            try {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Не удалось сохранить player-utilities.yml: " + ex.getMessage());
            try { Files.deleteIfExists(temp.toPath()); } catch (IOException ignored) { }
            return false;
        }
    }
}
