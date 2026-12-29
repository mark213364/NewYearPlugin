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
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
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
    private final Map<UUID, UUID> incomingRequests = new HashMap<>();
    private final Map<UUID, UUID> outgoingRequests = new HashMap<>();
    private final Map<Inventory, UUID> nickEditors = new HashMap<>();
    private final Map<UUID, String> nickOriginals = new HashMap<>();
    private record EnderSession(UUID owner, int page, int unlockedOnPage) { }
    private record NickColor(String id, ChatColor color, Material material, String display) { }
    private static final List<NickColor> NICK_COLORS = List.of(
            new NickColor("white", ChatColor.WHITE, Material.WHITE_WOOL, "Белый"),
            new NickColor("yellow", ChatColor.YELLOW, Material.YELLOW_WOOL, "Жёлтый"),
            new NickColor("gold", ChatColor.GOLD, Material.ORANGE_WOOL, "Золотой"),
            new NickColor("red", ChatColor.RED, Material.RED_WOOL, "Красный"),
            new NickColor("dark_red", ChatColor.DARK_RED, Material.RED_TERRACOTTA, "Тёмно-красный"),
            new NickColor("light_purple", ChatColor.LIGHT_PURPLE, Material.MAGENTA_WOOL, "Розовый"),
            new NickColor("dark_purple", ChatColor.DARK_PURPLE, Material.PURPLE_WOOL, "Фиолетовый"),
            new NickColor("blue", ChatColor.BLUE, Material.BLUE_WOOL, "Синий"),
            new NickColor("dark_blue", ChatColor.DARK_BLUE, Material.BLUE_TERRACOTTA, "Тёмно-синий"),
            new NickColor("aqua", ChatColor.AQUA, Material.LIGHT_BLUE_WOOL, "Голубой"),
            new NickColor("dark_aqua", ChatColor.DARK_AQUA, Material.CYAN_WOOL, "Бирюзовый"),
            new NickColor("green", ChatColor.GREEN, Material.LIME_WOOL, "Зелёный"),
            new NickColor("dark_green", ChatColor.DARK_GREEN, Material.GREEN_WOOL, "Тёмно-зелёный"),
            new NickColor("gray", ChatColor.GRAY, Material.LIGHT_GRAY_WOOL, "Серый"),
            new NickColor("dark_gray", ChatColor.DARK_GRAY, Material.GRAY_WOOL, "Тёмно-серый"),
            new NickColor("black", ChatColor.BLACK, Material.BLACK_WOOL, "Чёрный")
    );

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
            case "tpa" -> requestTeleport(player, args);
            case "tpaccept" -> acceptTeleport(player, args);
            case "tpacancel" -> cancelTeleport(player);
            case "nick", "nickname" -> openNickEditor(player);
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
        if (nickEditors.containsKey(event.getView().getTopInventory())) return;
        EnderSession session = sessions.get(event.getView().getTopInventory());
        if (session == null || event.getClickedInventory() != event.getView().getTopInventory()) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= session.unlockedOnPage()) event.setCancelled(true);
    }

    @EventHandler
    public void onEnderDrag(InventoryDragEvent event) {
        if (nickEditors.containsKey(event.getView().getTopInventory())) { event.setCancelled(true); return; }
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


    private void requestTeleport(Player player, String[] args) {
        if (args.length != 1) { player.sendMessage("§eИспользование: /tpa <игрок>"); return; }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) { player.sendMessage("§cИгрок не найден или не в сети."); return; }
        if (target.equals(player)) { player.sendMessage("§cНельзя отправить запрос самому себе."); return; }
        UUID requesterId = player.getUniqueId(), targetId = target.getUniqueId();
        if (outgoingRequests.containsKey(requesterId)) { player.sendMessage("§cУ вас уже есть активный запрос. Используйте §e/tpacancel§c."); return; }
        UUID previous = incomingRequests.put(targetId, requesterId);
        if (previous != null) {
            outgoingRequests.remove(previous);
            Player previousPlayer = Bukkit.getPlayer(previous);
            if (previousPlayer != null) previousPlayer.sendMessage("§eВаш запрос заменён новым запросом.");
        }
        outgoingRequests.put(requesterId, targetId);
        player.sendMessage("§aЗапрос на телепортацию отправлен игроку §f" + target.getName() + "§a.");
        target.sendMessage("§b✦ §f" + player.getName() + " §7хочет телепортироваться к вам.");
        target.sendMessage("§7Принять: §a/tpaccept " + player.getName() + " §8| §7Отклонить: §c/tpacancel");
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (targetId.equals(outgoingRequests.get(requesterId))) {
                outgoingRequests.remove(requesterId);
                incomingRequests.remove(targetId, requesterId);
                Player p = Bukkit.getPlayer(requesterId), t = Bukkit.getPlayer(targetId);
                if (p != null) p.sendMessage("§cЗапрос на телепортацию истёк.");
                if (t != null) t.sendMessage("§7Запрос на телепортацию истёк.");
            }
        }, 1200L);
    }

    private void acceptTeleport(Player target, String[] args) {
        UUID requesterId = incomingRequests.get(target.getUniqueId());
        if (requesterId == null) { target.sendMessage("§cУ вас нет входящих запросов на телепортацию."); return; }
        Player requester = Bukkit.getPlayer(requesterId);
        if (requester == null) {
            incomingRequests.remove(target.getUniqueId()); outgoingRequests.remove(requesterId);
            target.sendMessage("§cИгрок уже не в сети."); return;
        }
        if (args.length > 1 || (args.length == 1 && !requester.getName().equalsIgnoreCase(args[0]))) {
            target.sendMessage("§cНет активного запроса от указанного игрока."); return;
        }
        incomingRequests.remove(target.getUniqueId()); outgoingRequests.remove(requesterId);
        if (requester.teleport(target.getLocation())) {
            requester.sendMessage("§aВы телепортированы к §f" + target.getName() + "§a.");
            target.sendMessage("§aЗапрос игрока §f" + requester.getName() + " §aпринят.");
        } else {
            requester.sendMessage("§cНе удалось выполнить телепортацию.");
            target.sendMessage("§cНе удалось выполнить телепортацию.");
        }
    }

    private void cancelTeleport(Player player) {
        UUID id = player.getUniqueId(), targetId = outgoingRequests.remove(id);
        if (targetId != null) {
            incomingRequests.remove(targetId, id);
            Player target = Bukkit.getPlayer(targetId);
            if (target != null) target.sendMessage("§7Игрок §f" + player.getName() + " §7отменил запрос.");
            player.sendMessage("§aЗапрос на телепортацию отменён."); return;
        }
        UUID requesterId = incomingRequests.remove(id);
        if (requesterId != null) {
            outgoingRequests.remove(requesterId);
            Player requester = Bukkit.getPlayer(requesterId);
            if (requester != null) requester.sendMessage("§cИгрок §f" + player.getName() + " §cотклонил запрос.");
            player.sendMessage("§aЗапрос на телепортацию отклонён."); return;
        }
        player.sendMessage("§cУ вас нет активных запросов на телепортацию.");
    }

    private void openNickEditor(Player player) {
        Inventory inventory = Bukkit.createInventory(null, 54, "§3✦ Оформление ника");
        nickEditors.put(inventory, player.getUniqueId());
        nickOriginals.put(player.getUniqueId(), serializeNickStyle(player.getUniqueId()));
        renderNickEditor(player, inventory);
        player.openInventory(inventory);
    }

    private void renderNickEditor(Player player, Inventory inventory) {
        UUID uuid = player.getUniqueId();
        String root = "nick-style." + uuid + ".";
        String selectedColor = data.getString(root + "color", "white");
        NickColor color = NICK_COLORS.stream().filter(c -> c.id().equals(selectedColor)).findFirst().orElse(NICK_COLORS.get(0));
        boolean bold = data.getBoolean(root + "bold", false);
        boolean italic = data.getBoolean(root + "italic", false);
        boolean underlined = data.getBoolean(root + "underlined", false);
        boolean strikethrough = data.getBoolean(root + "strikethrough", false);
        ItemStack preview = new ItemStack(Material.NAME_TAG);
        ItemMeta previewMeta = preview.getItemMeta();
        if (previewMeta != null) {
            previewMeta.setDisplayName(color.color() + (bold ? "§l" : "") + (italic ? "§o" : "")
                    + (underlined ? "§n" : "") + (strikethrough ? "§m" : "") + player.getName());
            previewMeta.setLore(List.of("§7Так будет выглядеть ваш ник", "§8Текст ника не изменяется."));
            preview.setItemMeta(previewMeta);
        }
        inventory.setItem(4, preview);
        inventory.setItem(19, nickToggle(Material.IRON_INGOT, "§fЖирный", bold));
        inventory.setItem(21, nickToggle(Material.WRITABLE_BOOK, "§fКурсив", italic));
        inventory.setItem(23, nickToggle(Material.PAPER, "§fПодчёркнутый", underlined));
        inventory.setItem(25, nickToggle(Material.MAP, "§fЗачёркнутый", strikethrough));
        for (int i = 0; i < NICK_COLORS.size(); i++) {
            NickColor option = NICK_COLORS.get(i);
            ItemStack swatch = new ItemStack(option.material());
            ItemMeta meta = swatch.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(option.color() + option.display());
                List<String> lore = new ArrayList<>();
                lore.add("§7Нажмите, чтобы выбрать оттенок");
                if (option.id().equals(selectedColor)) lore.add("§a✓ Выбран");
                meta.setLore(lore);
                swatch.setItemMeta(meta);
            }
            inventory.setItem(28 + i, swatch);
        }
        inventory.setItem(49, nickButton(Material.EMERALD, "§aСохранить оформление",
                List.of("§7Стоимость: §b5 000 ❄ Снегокоинов", "§7Списание только при изменении настроек.")));
        inventory.setItem(45, nickButton(Material.BARRIER, "§cЗакрыть", List.of("§7Закрыть редактор")));
        inventory.setItem(53, nickButton(Material.BOOK, "§eСбросить оформление",
                List.of("§7Вернуть белый цвет и обычный формат.")));
    }

    private ItemStack nickToggle(Material material, String name, boolean enabled) {
        return nickButton(material, name, List.of(enabled ? "§aВключено" : "§7Выключено", "§eНажмите, чтобы переключить"));
    }

    private ItemStack nickButton(Material material, String name, List<String> lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(name);
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler
    public void onNickEditorClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        UUID owner = nickEditors.get(top);
        if (owner == null) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || !owner.equals(player.getUniqueId())) return;
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= top.getSize()) return;
        String root = "nick-style." + owner + ".";
        if (slot >= 28 && slot <= 43) {
            data.set(root + "color", NICK_COLORS.get(slot - 28).id());
        } else if (slot == 19) data.set(root + "bold", !data.getBoolean(root + "bold", false));
        else if (slot == 21) data.set(root + "italic", !data.getBoolean(root + "italic", false));
        else if (slot == 23) data.set(root + "underlined", !data.getBoolean(root + "underlined", false));
        else if (slot == 25) data.set(root + "strikethrough", !data.getBoolean(root + "strikethrough", false));
        else if (slot == 53) {
            data.set(root, null);
            if (!save()) player.sendMessage("§cНе удалось сбросить оформление.");
            else player.sendMessage("§aОформление ника сброшено.");
            applyNickname(player);
            renderNickEditor(player, top);
            return;
        } else if (slot == 49) {
            String current = serializeNickStyle(owner);
            String previous = data.getString(root + "purchased", "white:false:false:false:false");
            if (current.equals(previous)) {
                player.sendMessage("§eУ вас уже сохранено такое оформление.");
                return;
            }
            if (!plugin.getSnowCoinManager().withdraw(owner, 5_000L, "изменение оформления ника")) {
                player.sendMessage("§cДля изменения оформления нужно §b5 000 ❄ Снегокоинов§c.");
                return;
            }
            data.set(root + "purchased", current);
            if (!save()) {
                data.set(root + "purchased", previous.isEmpty() ? null : previous);
                plugin.getSnowCoinManager().deposit(owner, 5_000L, "возврат за неудачное оформление ника");
                player.sendMessage("§cНе удалось сохранить оформление. Снегокоины возвращены.");
                return;
            }
            nickOriginals.put(owner, current);
            applyNickname(player);
            player.sendMessage("§a✦ Оформление ника сохранено за §b5 000 ❄§a.");
            renderNickEditor(player, top);
            return;
        } else if (slot == 45) {
            player.closeInventory();
            return;
        } else return;
        renderNickEditor(player, top);
    }

    @EventHandler
    public void onNickEditorClose(InventoryCloseEvent event) {
        UUID owner = nickEditors.remove(event.getInventory());
        if (owner == null) return;
        String original = nickOriginals.remove(owner);
        if (original == null) return;
        String[] parts = original.split(":");
        String root = "nick-style." + owner + ".";
        data.set(root + "color", parts[0]);
        data.set(root + "bold", Boolean.parseBoolean(parts[1]));
        data.set(root + "italic", Boolean.parseBoolean(parts[2]));
        data.set(root + "underlined", Boolean.parseBoolean(parts[3]));
        data.set(root + "strikethrough", Boolean.parseBoolean(parts[4]));
    }

    private String serializeNickStyle(UUID uuid) {
        String root = "nick-style." + uuid + ".";
        return data.getString(root + "color", "white") + ":"
                + data.getBoolean(root + "bold", false) + ":"
                + data.getBoolean(root + "italic", false) + ":"
                + data.getBoolean(root + "underlined", false) + ":"
                + data.getBoolean(root + "strikethrough", false);
    }

    private void applyNickname(Player player) {
        String root = "nick-style." + player.getUniqueId() + ".";
        NickColor color = NICK_COLORS.stream()
                .filter(c -> c.id().equals(data.getString(root + "color", "white")))
                .findFirst().orElse(NICK_COLORS.get(0));
        String shown = color.color().toString()
                + (data.getBoolean(root + "bold", false) ? "§l" : "")
                + (data.getBoolean(root + "italic", false) ? "§o" : "")
                + (data.getBoolean(root + "underlined", false) ? "§n" : "")
                + (data.getBoolean(root + "strikethrough", false) ? "§m" : "")
                + player.getName();
        player.setDisplayName(shown);
        player.setPlayerListName(shown);
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        applyNickname(event.getPlayer());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId(), targetId = outgoingRequests.remove(id);
        if (targetId != null) {
            incomingRequests.remove(targetId, id);
            Player target = Bukkit.getPlayer(targetId);
            if (target != null) target.sendMessage("§7Запрос отменён: игрок вышел.");
        }
        UUID requesterId = incomingRequests.remove(id);
        if (requesterId != null) {
            outgoingRequests.remove(requesterId);
            Player requester = Bukkit.getPlayer(requesterId);
            if (requester != null) requester.sendMessage("§7Запрос отменён: игрок вышел.");
        }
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
        } else if (command.getName().equalsIgnoreCase("tpa") && args.length == 1) {
            for (Player online : Bukkit.getOnlinePlayers()) suggestions.add(online.getName());
        } else if (sender instanceof Player player && args.length == 1
                && (command.getName().equalsIgnoreCase("home") || command.getName().equalsIgnoreCase("delhome") || command.getName().equalsIgnoreCase("sethome"))) {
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
