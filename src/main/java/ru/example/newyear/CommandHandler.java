package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

public class CommandHandler implements CommandExecutor, TabCompleter {
    private static final String ADMIN = "newyear.admin";
    private final NewYearPlugin plugin;

    public CommandHandler(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "artifacts", "artifact" -> {
                if (sender instanceof Player player) plugin.getArtifactGUI().openCategories(player);
                else sender.sendMessage("§cТолько для игроков.");
            }
            case "enchants", "enchantments" -> {
                if (sender instanceof Player player) plugin.getEnchantmentGUI().open(player);
                else sender.sendMessage("§cТолько для игроков.");
            }
            case "pass" -> {
                if (sender instanceof Player player) plugin.getHubGUI().openPass(player);
                else sender.sendMessage("§cТолько для игроков.");
            }
            case "menu" -> {
                if (sender instanceof Player player) plugin.getHubGUI().openMain(player);
                else sender.sendMessage("§cТолько для игроков.");
            }
            case "snow" -> {
                if (args.length != 2 || !args[1].equalsIgnoreCase("join")) {
                    sender.sendMessage("§eИспользование: /" + label + " snow join");
                } else if (sender instanceof Player player) {
                    plugin.getSnowFightManager().joinArena(player);
                } else sender.sendMessage("§cТолько для игроков.");
            }
            case "event" -> handleEvent(sender, label, args);
            case "boss" -> handleBossCommand(sender, label, args);
            case "admin" -> handleAdmin(sender, label, args);
            case "stats" -> showStats(sender, args);
            case "top" -> showTop(sender, args);
            default -> sendHelp(sender);
        }
        return true;
    }

    private void handleBossCommand(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            noPerm(sender);
            return;
        }
        if (args.length != 4 || !args[1].equalsIgnoreCase("spawn")) {
            sender.sendMessage("§e/" + label + " boss spawn <krampus|tree|golem> <common|uncommon|rare|epic|legendary>");
            return;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cКоманда доступна игроку: место спавна берётся из вашей позиции.");
            return;
        }
        String id = args[2].toLowerCase();
        if (!List.of("krampus", "tree", "golem").contains(id)) {
            sender.sendMessage("§cНеизвестный босс. Доступны: krampus, tree, golem.");
            return;
        }
        plugin.getHolidayBossManager().startBoss(id, player.getLocation(), args[3]);
    }

    private void handleEvent(CommandSender sender, String label, String[] args) {
        if (args.length < 2) {
            sender.sendMessage("§eИспользование: /" + label + " event delay|gps <grinch|hunt|snow|krampus|tree|golem>");
            return;
        }
        switch (args[1].toLowerCase()) {
            case "delay" -> {
                sender.sendMessage("§6--- До следующего появления событий ---");
                sendDelay(sender, "Гринч", plugin.getGrinchManager().getDelaySeconds());
                sendDelay(sender, "Охота за подарками", plugin.getTreasureHuntManager().getDelaySeconds());
                sendDelay(sender, "Снежный бой", plugin.getSnowFightManager().getDelaySeconds());
            }
            case "gps" -> {
                if (args.length != 3) {
                    sender.sendMessage("§eИспользование: /" + label + " event gps <grinch|hunt|snow>");
                    return;
                }
                Location location = switch (args[2].toLowerCase()) {
                    case "grinch" -> plugin.getGrinchManager().getActiveBossLocation();
                    case "hunt" -> plugin.getTreasureHuntManager().getActiveChest();
                    case "snow" -> plugin.getSnowFightManager().isActive()
                            ? plugin.getSnowFightManager().getEventLocation() : null;
                    case "krampus", "tree", "golem" -> plugin.getHolidayBossManager().getBossLocation(args[2].toLowerCase());
                    default -> null;
                };
                if (!List.of("grinch", "hunt", "snow", "krampus", "tree", "golem").contains(args[2].toLowerCase())) {
                    sender.sendMessage("§cНеизвестное событие. Используйте grinch, hunt или snow.");
                } else if (location == null) {
                    sender.sendMessage("§cЭто событие сейчас не активно или его координаты недоступны.");
                } else {
                    sender.sendMessage("§b✦ Координаты события: §f" + location.getWorld().getName()
                            + " §eX: " + location.getBlockX() + " Y: " + location.getBlockY()
                            + " Z: " + location.getBlockZ());
                }
            }
            default -> sender.sendMessage("§eИспользование: /" + label + " event delay|gps <grinch|hunt|snow>");
        }
    }

    private void sendDelay(CommandSender sender, String name, long seconds) {
        sender.sendMessage("§e" + name + ": §f" + (seconds < 0 ? "автозапуск не запланирован" : formatTime(seconds)));
    }

    private void handleAdmin(CommandSender sender, String label, String[] args) {
        if (!sender.hasPermission(ADMIN)) {
            noPerm(sender);
            return;
        }
        if (args.length < 2) {
            sender.sendMessage("§e/ny admin status|start|stop|reload|hunt|boss|trader|pass|items");
            return;
        }
        switch (args[1].toLowerCase()) {
            case "pass" -> {
                if (args.length != 4 || !args[2].equalsIgnoreCase("premium")) {
                    sender.sendMessage("§e/ny admin pass premium <игрок>");
            sender.sendMessage("§e/ny admin items §7— каталог всех особых предметов");
                    return;
                }
                var target = Bukkit.getOfflinePlayer(args[3]);
                if (!target.hasPlayedBefore() && !target.isOnline()) {
                    sender.sendMessage("§cИгрок не найден.");
                    return;
                }
                plugin.getNewYearPassManager().setPremium(target.getUniqueId(), true);
                sender.sendMessage("§aПремиум-ветка пропуска открыта игроку §e" + target.getName());
                if (target.isOnline()) target.getPlayer().sendMessage("§dВам открыта премиум-ветка новогоднего пропуска!");
            }
            case "items" -> {
                if (sender instanceof Player player) plugin.getAdminItemsGUI().open(player, 0);
                else sender.sendMessage("§cКоманда доступна только из игры.");
            }
            case "boss", "bosses" -> handleAdminBoss(sender, label, args);
            case "trader" -> handleAdminTrader(sender, label, args);
            case "status" -> {
                sender.sendMessage("§6--- Состояние новогодних событий ---");
                sender.sendMessage("§eГринч: §f" + (plugin.getGrinchManager().isActive() ? "активен" : "не активен"));
                sender.sendMessage("§eОхота: §f" + (plugin.getTreasureHuntManager().isActive() ? "активна" : "не активна"));
                sender.sendMessage("§eСнежный бой: §f" + (plugin.getSnowFightManager().isActive() ? "активен" : "не активен"));
                sender.sendMessage("§eКрампус: §f" + (plugin.getHolidayBossManager().isActive("krampus") ? "активен" : "не активен"));
                sender.sendMessage("§eПроклятая ёлка: §f" + (plugin.getHolidayBossManager().isActive("tree") ? "активна" : "не активна"));
                sender.sendMessage("§eСнежный голем: §f" + (plugin.getHolidayBossManager().isActive("golem") ? "активен" : "не активен"));
            }
            case "start", "stop" -> {
                if (args.length != 3) {
                    sender.sendMessage("§eИспользование: /" + label + " admin " + args[1] + " <grinch|hunt|snow|krampus|tree|golem>");
                    return;
                }
                boolean start = args[1].equalsIgnoreCase("start");
                switch (args[2].toLowerCase()) {
                    case "grinch" -> {
                        if (start) plugin.getGrinchManager().spawnAtConfiguredLocation();
                        else plugin.getGrinchManager().stopBoss();
                    }
                    case "hunt" -> {
                        if (start) plugin.getTreasureHuntManager().spawnEvent();
                        else plugin.getTreasureHuntManager().stopEvent();
                    }
                    case "snow" -> {
                        if (start) plugin.getSnowFightManager().startNow();
                        else plugin.getSnowFightManager().stop();
                    }
                    case "krampus", "tree", "golem" -> {
                        if (start) {
                            if (sender instanceof Player player) plugin.getHolidayBossManager().startBoss(args[2], player.getLocation());
                            else sender.sendMessage("§cДля запуска босса укажите точку из игры: /ny admin start " + args[2]);
                        } else plugin.getHolidayBossManager().stopBoss(args[2].toLowerCase());
                    }
                    default -> sender.sendMessage("§cНеизвестное событие.");
                }
            }
            case "hunt" -> {
                if (args.length < 3 || args[2].equalsIgnoreCase("status")) {
                    Location location = plugin.getTreasureHuntManager().getActiveChest();
                    if (location == null) sender.sendMessage("§b❄ §fСейчас охота за подарками не активна.");
                    else sender.sendMessage("§b❄ §fАктивна группа из §e"
                            + plugin.getTreasureHuntManager().getActiveChestCount() + " §fсундуков. Первый: §e"
                            + location.getWorld().getName() + " " + location.getBlockX() + " "
                            + location.getBlockY() + " " + location.getBlockZ());
                } else if (args[2].equalsIgnoreCase("stop")) {
                    plugin.getTreasureHuntManager().stopEvent();
                    sender.sendMessage("§cОхота за подарками остановлена.");
                } else {
                    plugin.getTreasureHuntManager().spawnEvent(args[2]);
                    sender.sendMessage("§aЗапуск охоты за подарками: §e" + args[2]);
                }
            }
            case "reload" -> {
                for (Player online : Bukkit.getOnlinePlayers()) online.closeInventory();
                plugin.getConfigManager().reload();
                plugin.getSnowCoinManager().reload();
                plugin.getRouletteManager().loadRewards();
                plugin.reloadGuiManagers();
                plugin.getSnowFightManager().start();
                plugin.getTreasureHuntManager().start();
                plugin.getGrinchManager().start();
                plugin.getWinterWeatherManager().start();
                sender.sendMessage("§aКонфиги проверены и перезагружены! Существующие настройки сохранены.");
            }
            default -> sender.sendMessage("§e/ny admin status|start|stop|reload|grinch|hunt|boss|trader|pass|items");
        }
    }

    private void handleAdminBoss(CommandSender sender, String label, String[] args) {
        if (args.length < 3) {
            sender.sendMessage("§e/ny admin boss spawn|stop|status <krampus|tree|golem> [игрок]");
            return;
        }
        String action = args[2].toLowerCase();
        if (action.equals("status")) {
            if (args.length == 3) {
                for (String id : List.of("krampus", "tree", "golem")) {
                    sender.sendMessage("§e" + id + ": §f" + (plugin.getHolidayBossManager().isActive(id) ? "активен" : "не активен"));
                }
                return;
            }
            if (args.length == 4 && List.of("krampus", "tree", "golem").contains(args[3].toLowerCase())) {
                String id = args[3].toLowerCase();
                Location location = plugin.getHolidayBossManager().getBossLocation(id);
                if (location == null) sender.sendMessage("§cБосс сейчас не активен.");
                else sender.sendMessage("§aБосс активен: §f" + location.getWorld().getName() + " "
                        + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ());
                return;
            }
            sender.sendMessage("§e/ny admin boss status [krampus|tree|golem]");
            return;
        }
        if (args.length < 4 || !List.of("krampus", "tree", "golem").contains(args[3].toLowerCase())) {
            sender.sendMessage("§e/ny admin boss spawn|stop <krampus|tree|golem> [игрок]");
            return;
        }
        String id = args[3].toLowerCase();
        if (action.equals("stop")) {
            plugin.getHolidayBossManager().stopBoss(id);
            sender.sendMessage("§cБосс " + id + " остановлен.");
            return;
        }
        if (!action.equals("spawn") && !action.equals("start")) {
            sender.sendMessage("§eДействия: spawn, stop, status");
            return;
        }
        Player target = sender instanceof Player player ? player : null;
        if (args.length >= 5) target = Bukkit.getPlayerExact(args[4]);
        if (target == null) {
            sender.sendMessage("§cДля спавна из консоли укажите онлайн-игрока: /ny admin boss spawn " + id + " <игрок>");
            return;
        }
        plugin.getHolidayBossManager().startBoss(id, target.getLocation());
        sender.sendMessage("§aЗапрошен спавн босса §e" + id + "§a возле §e" + target.getName());
    }

    private void handleAdminTrader(CommandSender sender, String label, String[] args) {
        if (args.length != 3) {
            sender.sendMessage("§e/ny admin trader spawn|stop|status");
            return;
        }
        switch (args[2].toLowerCase()) {
            case "status" -> {
                Location location = plugin.getWinterTraderManager().getActiveLocation();
                if (location == null) sender.sendMessage("§7Зимний торговец сейчас не активен.");
                else sender.sendMessage("§aТорговец активен: §f" + location.getWorld().getName() + " "
                        + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ());
            }
            case "spawn", "start" -> {
                if (plugin.getWinterTraderManager().spawnNow()) sender.sendMessage("§aЗимний торговец вызван.");
                else sender.sendMessage("§cТорговец уже активен или не удалось найти безопасное место в загруженных чанках.");
            }
            case "stop" -> {
                if (plugin.getWinterTraderManager().removeActiveTrader()) sender.sendMessage("§cАктивный зимний торговец удалён.");
                else sender.sendMessage("§7Активного торговца нет.");
            }
            default -> sender.sendMessage("§e/ny admin trader spawn|stop|status");
        }
    }

    private void showStats(CommandSender sender, String[] args) {
        String targetName = args.length >= 2 ? args[1] : sender instanceof Player p ? p.getName() : null;
        if (targetName == null) {
            sender.sendMessage("§cУкажите игрока: /ny stats <игрок>");
            return;
        }
        var target = Bukkit.getOfflinePlayer(targetName);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            sender.sendMessage("§cИгрок не найден.");
            return;
        }
        var progress = plugin.getProgressManager();
        sender.sendMessage("§6--- Статистика " + target.getName() + " ---");
        sender.sendMessage("§eУчастия в победах над Гринчем: §6" + progress.getStat(target.getUniqueId(), "grinch_kills"));
        sender.sendMessage("§eНайденные сундуки: §6" + progress.getStat(target.getUniqueId(), "treasures"));
        sender.sendMessage("§eПопадания в снежном бою: §6" + progress.getStat(target.getUniqueId(), "snow_hits"));
        sender.sendMessage("§eУбийства мобов: §6" + progress.getStat(target.getUniqueId(), "kills"));
        sender.sendMessage("§eПрестиж: §6" + progress.getPrestige(target.getUniqueId()));
        sender.sendMessage("§eТитул: §6" + progress.getTitle(target.getUniqueId()));
        if (target.isOnline()) sender.sendMessage("§eПодарков в инвентаре: §6"
                + plugin.getGiftManager().countGifts(target.getPlayer()));
    }

    private void showTop(CommandSender sender, String[] args) {
        String stat = args.length >= 2 ? args[1].toLowerCase() : "snow_hits";
        String labelText;
        switch (stat) {
            case "grinch", "grinch_kills" -> { stat = "grinch_kills"; labelText = "победы над Гринчем"; }
            case "treasures" -> labelText = "найденные сундуки";
            case "kills" -> labelText = "убийства мобов";
            case "snow", "snow_hits" -> { stat = "snow_hits"; labelText = "попадания в снежном бою"; }
            default -> { sender.sendMessage("§e/ny top [snow|grinch|treasures|kills]"); return; }
        }
        sender.sendMessage("§6--- Глобальный топ: " + labelText + " ---");
        var rows = plugin.getProgressManager().top(stat, 10);
        int place = 1;
        for (var entry : rows) {
            if (entry.getValue() <= 0) continue;
            sender.sendMessage("§e" + place++ + ". §6"
                    + plugin.getProgressManager().getName(java.util.UUID.fromString(entry.getKey()))
                    + " §7— §f" + entry.getValue());
        }
        if (place == 1) sender.sendMessage("§7Пока нет записей.");
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6--- NewYear — помощь ---");
        sender.sendMessage("§e/ny menu §7— главное меню");
        sender.sendMessage("§e/ny enchants §7— особые зачарования");
        sender.sendMessage("§e/ny artifacts §7— каталог сфер и талисманов");
        sender.sendMessage("§e/ny stats [игрок] §7— статистика");
        sender.sendMessage("§e/ny top [snow|grinch|treasures|kills] §7— рекорды");
        sender.sendMessage("§e/ny event delay §7— время до следующих событий");
        sender.sendMessage("§e/ny event gps <grinch|hunt|snow|krampus|tree|golem> §7— координаты активного события");
        sender.sendMessage("§e/ny snow join §7— телепорт на арену снежного боя");
        sender.sendMessage("§e/ny pass §7— новогодний пропуск");
        if (sender.hasPermission(ADMIN)) sender.sendMessage("§e/ny boss spawn <krampus|tree|golem> <редкость> §7— призвать босса");
        if (sender.hasPermission(ADMIN)) {
            sender.sendMessage("§6Администрирование:");
            sender.sendMessage("§e/ny admin status");
            sender.sendMessage("§e/ny admin start|stop <grinch|hunt|snow|krampus|tree|golem>");
            sender.sendMessage("§e/ny admin boss spawn|stop|status <krampus|tree|golem> [игрок]");
            sender.sendMessage("§e/ny admin trader spawn|stop|status");
            sender.sendMessage("§e/ny admin hunt <редкость|status|stop>");
            sender.sendMessage("§e/ny admin reload");
            sender.sendMessage("§e/ny admin pass premium <игрок>");
            sender.sendMessage("§e/ny admin items §7— каталог особых предметов");
        }
    }

    private void noPerm(CommandSender sender) {
        sender.sendMessage("§cНедостаточно прав.");
    }

    private String formatTime(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        if (hours > 0) return hours + " ч " + minutes + " мин " + secs + " сек";
        return minutes + " мин " + secs + " сек";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        boolean admin = sender.hasPermission(ADMIN);
        if (args.length == 1) {
            out.addAll(List.of("menu", "enchants", "artifacts", "stats", "top", "event", "snow", "pass", "boss"));
            if (admin) out.add("admin");
            return filter(out, args[0]);
        }
        if (args[0].equalsIgnoreCase("boss") && args.length == 2) {
            out.add("spawn");
            return filter(out, args[1]);
        }
        if (args[0].equalsIgnoreCase("boss") && args.length == 3 && args[1].equalsIgnoreCase("spawn")) {
            out.addAll(List.of("krampus", "tree", "golem"));
            return filter(out, args[2]);
        }
        if (args[0].equalsIgnoreCase("boss") && args.length == 4 && args[1].equalsIgnoreCase("spawn")) {
            out.addAll(List.of("common", "uncommon", "rare", "epic", "legendary"));
            return filter(out, args[3]);
        }
        if (args[0].equalsIgnoreCase("snow") && args.length == 2) {
            out.add("join");
            return filter(out, args[1]);
        }
        if (args[0].equalsIgnoreCase("event") && args.length == 2) {
            out.addAll(List.of("delay", "gps"));
            return filter(out, args[1]);
        }
        if (args[0].equalsIgnoreCase("event") && args.length == 3 && args[1].equalsIgnoreCase("gps")) {
            out.addAll(List.of("grinch", "hunt", "snow", "krampus", "tree", "golem"));
            return filter(out, args[2]);
        }
        if (args[0].equalsIgnoreCase("stats") && args.length == 2) {
            for (Player player : Bukkit.getOnlinePlayers()) out.add(player.getName());
            return filter(out, args[1]);
        }
        if (args[0].equalsIgnoreCase("top") && args.length == 2) {
            out.addAll(List.of("snow", "grinch", "treasures", "kills"));
            return filter(out, args[1]);
        }
        if (!admin || !args[0].equalsIgnoreCase("admin")) return out;
        if (args.length == 2) {
            out.addAll(List.of("status", "start", "stop", "reload", "hunt", "boss", "trader", "pass", "items"));
            return filter(out, args[1]);
        }
        if (args.length == 3 && (args[1].equalsIgnoreCase("start") || args[1].equalsIgnoreCase("stop"))) {
            out.addAll(List.of("grinch", "hunt", "snow", "krampus", "tree", "golem"));
            return filter(out, args[2]);
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("boss")) {
            out.addAll(List.of("spawn", "stop", "status"));
            return filter(out, args[2]);
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("boss")) {
            out.addAll(List.of("krampus", "tree", "golem"));
            return filter(out, args[3]);
        }
        if (args.length == 5 && args[1].equalsIgnoreCase("boss")
                && (args[2].equalsIgnoreCase("spawn") || args[2].equalsIgnoreCase("start"))) {
            for (Player player : Bukkit.getOnlinePlayers()) out.add(player.getName());
            return filter(out, args[4]);
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("trader")) {
            out.addAll(List.of("spawn", "stop", "status"));
            return filter(out, args[2]);
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("pass")) {
            out.add("premium");
            return filter(out, args[2]);
        }
        if (args.length == 4 && args[1].equalsIgnoreCase("pass") && args[2].equalsIgnoreCase("premium")) {
            for (Player player : Bukkit.getOnlinePlayers()) out.add(player.getName());
            return filter(out, args[3]);
        }
        if (args.length == 3 && args[1].equalsIgnoreCase("hunt")) {
            out.addAll(List.of("status", "random", "common", "uncommon", "rare", "epic", "legendary", "stop"));
            return filter(out, args[2]);
        }
        return out;
    }

    private List<String> filter(List<String> values, String prefix) {
        List<String> result = new ArrayList<>();
        for (String value : values) if (value.toLowerCase().startsWith(prefix.toLowerCase())) result.add(value);
        return result;
    }
}
