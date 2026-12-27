package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class CommandHandler implements CommandExecutor, TabCompleter {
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
            case "menu" -> {
                if (sender instanceof Player player) plugin.getHubGUI().openMain(player);
                else sender.sendMessage("§cТолько для игроков.");
            }
            case "grinch" -> {
                if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                if (args.length >= 2 && args[1].equalsIgnoreCase("stop")) {
                    plugin.getGrinchManager().stopBoss();
                    sender.sendMessage("§cГринч остановлен.");
                    return true;
                }
                if (!(sender instanceof Player player)) {
                    sender.sendMessage("§cДля спавна Гринча используйте команду из игры.");
                    return true;
                }
                String rarity = args.length >= 2 ? args[1] : "random";
                plugin.getGrinchManager().spawn(player.getLocation(), rarity);
            }
            case "reload" -> {
                if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                for (Player online : Bukkit.getOnlinePlayers()) online.closeInventory();
                plugin.getConfigManager().reload();
                plugin.getRouletteManager().loadRewards();
                plugin.reloadGuiManagers();
                plugin.getSnowFightManager().start();
                plugin.getTreasureHuntManager().start();
                plugin.getGrinchManager().start();
                plugin.getWinterWeatherManager().start();
                sender.sendMessage("§a[NewYearPlugin] Конфиги проверены и перезагружены! Отсутствующие параметры добавлены без перезаписи ваших настроек.");
            }
            case "hunt" -> {
                if (args.length < 2 || args[1].equalsIgnoreCase("status")) {
                    var location = plugin.getTreasureHuntManager().getActiveChest();
                    if (location == null) {
                        sender.sendMessage("§b❄ §fСейчас праздничный сундук не найден.");
                    } else {
                        sender.sendMessage("§b❄ §fАктивна группа из §e"
                                + plugin.getTreasureHuntManager().getActiveChestCount() + " §fсундуков.");
                        sender.sendMessage("§7Первый сундук: §b"
                                + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ());
                    }
                    return true;
                }
                if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                if (!args[1].equalsIgnoreCase("stop")
                        && !args[1].equalsIgnoreCase("start")
                        && !args[1].equalsIgnoreCase("spawn")) {
                    plugin.getTreasureHuntManager().spawnEvent(args[1]);
                    sender.sendMessage("§aЗапуск охоты за подарками: §e" + args[1]);
                    return true;
                }
                switch (args[1].toLowerCase()) {
                    case "start", "spawn" -> {
                        plugin.getTreasureHuntManager().spawnEvent();
                        sender.sendMessage("§aКоманда запуска охоты отправлена.");
                    }
                    case "stop" -> {
                        plugin.getTreasureHuntManager().stopEvent();
                        sender.sendMessage("§cТекущий сундук удалён.");
                    }
                    default -> sender.sendMessage("§eИспользование: /" + label + " hunt <common|uncommon|rare|epic|legendary>|stop");
                }
            }
            case "admin" -> {
                if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                if (args.length < 2) {
                    sender.sendMessage("§e/ny admin status|start|stop|reload");
                    return true;
                }
                switch (args[1].toLowerCase()) {
                    case "status" -> {
                        sender.sendMessage("§6--- Состояние новогодних событий ---");
                        sender.sendMessage("§eГринч: §f" + (plugin.getGrinchManager().isActive() ? "активен" : "не активен"));
                        sender.sendMessage("§eОхота: §f" + (plugin.getTreasureHuntManager().isActive() ? "активна" : "не активна"));
                        sender.sendMessage("§eСнежный бой: §f" + (plugin.getSnowFightManager().isActive() ? "активен" : "не активен"));
                    }
                    case "start", "stop" -> {
                        if (args.length < 3) {
                            sender.sendMessage("§e/ny admin " + args[1] + " grinch|hunt|snow");
                            return true;
                        }
                        boolean start = args[1].equalsIgnoreCase("start");
                        switch (args[2].toLowerCase()) {
                            case "grinch" -> { if (start) plugin.getGrinchManager().spawnAtConfiguredLocation(); else plugin.getGrinchManager().stopBoss(); }
                            case "hunt" -> { if (start) plugin.getTreasureHuntManager().spawnEvent(); else plugin.getTreasureHuntManager().stopEvent(); }
                            case "snow" -> { if (start) plugin.getSnowFightManager().startNow(); else plugin.getSnowFightManager().stop(); }
                            default -> sender.sendMessage("§cНеизвестное событие.");
                        }
                    }
                    case "reload" -> {
                        for (Player online : Bukkit.getOnlinePlayers()) online.closeInventory();
                        plugin.getConfigManager().reload();
                        plugin.getRouletteManager().loadRewards();
                        plugin.reloadGuiManagers();
                        plugin.getSnowFightManager().start();
                        plugin.getTreasureHuntManager().start();
                        plugin.getGrinchManager().start();
                        plugin.getWinterWeatherManager().start();
                        sender.sendMessage("§aКонфиги проверены и перезагружены! Новые параметры добавлены, существующие настройки сохранены.");
                    }
                    default -> sender.sendMessage("§e/ny admin status|start|stop|reload");
                }
            }
            case "snow" -> {
                if (args.length < 2) {
                    sender.sendMessage("§eИспользование: /" + label + " snow join");
                    return true;
                }
                if (args[1].equalsIgnoreCase("join")) {
                    if (sender instanceof Player p) {
                        plugin.getSnowFightManager().joinArena(p);
                    } else sender.sendMessage("§cТолько для игроков.");
                }
            }
            case "event" -> {
                if (args.length < 2) {
                    sender.sendMessage("§eИспользование: /" + label + " event delay|start|stop");
                    return true;
                }
                if (args[1].equalsIgnoreCase("delay")) {
                    long sec = plugin.getSnowFightManager().getDelaySeconds();
                    sender.sendMessage("§aДо следующего ивента: §e" + (sec < 0 ? "не запланирован" : formatTime(sec)));
                    return true;
                }
                if (args[1].equalsIgnoreCase("start")) {
                    if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                    plugin.getSnowFightManager().startNow();
                    sender.sendMessage("§aСнежный бой запущен!");
                }
                if (args[1].equalsIgnoreCase("stop")) {
                    if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                    plugin.getSnowFightManager().stop();
                    sender.sendMessage("§cИвент остановлен.");
                }
            }
            case "stats" -> {
                String targetName = args.length >= 2 ? args[1]
                        : sender instanceof Player p ? p.getName() : null;
                if (targetName == null) {
                    sender.sendMessage("§cУкажите игрока: /ny stats <игрок>");
                    return true;
                }
                var target = Bukkit.getOfflinePlayer(targetName);
                if (!target.hasPlayedBefore() && !target.isOnline()) {
                    sender.sendMessage("§cИгрок не найден.");
                    return true;
                }
                var progress = plugin.getProgressManager();
                sender.sendMessage("§6--- Статистика " + target.getName() + " ---");
                sender.sendMessage("§eУчастия в победах над Гринчем: §6" + progress.getStat(target.getUniqueId(), "grinch_kills"));
                sender.sendMessage("§eНайденные сундуки: §6" + progress.getStat(target.getUniqueId(), "treasures"));
                sender.sendMessage("§eПопадания в снежном бою: §6" + progress.getStat(target.getUniqueId(), "snow_hits"));
                sender.sendMessage("§eУбийства мобов: §6" + progress.getStat(target.getUniqueId(), "kills"));
                sender.sendMessage("§eПрестиж: §6" + progress.getPrestige(target.getUniqueId()));
                sender.sendMessage("§eТитул: §6" + progress.getTitle(target.getUniqueId()));
                if (target.isOnline()) {
                    sender.sendMessage("§eПодарков в инвентаре: §6"
                            + plugin.getGiftManager().countGifts(target.getPlayer()));
                }
            }
            case "top" -> {
                String stat = args.length >= 2 ? args[1].toLowerCase() : "snow_hits";
                String labelText;
                switch (stat) {
                    case "grinch", "grinch_kills" -> { stat = "grinch_kills"; labelText = "победы над Гринчем"; }
                    case "treasures" -> labelText = "найденные сундуки";
                    case "kills" -> labelText = "убийства мобов";
                    case "snow", "snow_hits" -> { stat = "snow_hits"; labelText = "попадания в снежном бою"; }
                    default -> { sender.sendMessage("§e/ny top [snow|grinch|treasures|kills]"); return true; }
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
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6--- NewYear — помощь ---");
        sender.sendMessage("§e/ny menu §7— главное меню новогоднего хаба");
        sender.sendMessage("§e/ny enchants §7— книга особых зачарований");
        sender.sendMessage("§e/ny artifacts §7— каталог сфер и талисманов");
        sender.sendMessage("§e/ny event delay §7— время до снежного боя");
        sender.sendMessage("§e/ny snow join §7— телепорт на арену");
        sender.sendMessage("§e/ny hunt [status|редкость] §7— состояние или запуск охоты");
        sender.sendMessage("§e/ny stats [игрок] §7— статистика");
        sender.sendMessage("§e/ny top [snow|grinch|treasures|kills] §7— глобальные рекорды");
        sender.sendMessage("§e/ny admin status|start|stop|reload §7— управление событиями (админ)");
        if (sender.hasPermission("newyear.admin")) {
            sender.sendMessage("§e/ny reload §7— перезагрузить конфиги");
            sender.sendMessage("§e/ny grinch <редкость>|stop §7— спавн Гринча выбранного уровня");
            sender.sendMessage("§e/ny event start|stop §7— запуск/остановка снежного боя");
            sender.sendMessage("§e/ny hunt <редкость>|stop §7— запуск охоты выбранного уровня");
        }
    }

    private boolean noPerm(CommandSender sender) {
        sender.sendMessage("§cНедостаточно прав.");
        return true;
    }

    private String formatTime(long sec) {
        long m = sec / 60;
        long s = sec % 60;
        return m + " мин " + s + " сек";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("event");
            out.add("menu");
            out.add("enchants");
            out.add("artifacts");
            out.add("grinch");
            out.add("snow");
            out.add("hunt");
            out.add("stats");
            out.add("top");
            out.add("admin");
            if (sender.hasPermission("newyear.admin")) out.add("reload");
            return filter(out, args[0]);
        }
        if (args.length == 2) {
            if (args[0].equalsIgnoreCase("grinch") && sender.hasPermission("newyear.admin")) {
                out.addAll(List.of("random", "common", "uncommon", "rare", "epic", "legendary", "stop"));
                return filter(out, args[1]);
            }
            if (args[0].equalsIgnoreCase("event")) {
                out.add("delay");
                if (sender.hasPermission("newyear.admin")) {
                    out.add("start");
                    out.add("stop");
                }
                return filter(out, args[1]);
            }
            if (args[0].equalsIgnoreCase("snow")) {
                out.add("join");
                return filter(out, args[1]);
            }
            if (args[0].equalsIgnoreCase("hunt")) {
                out.add("status");
                if (sender.hasPermission("newyear.admin")) {
                    out.addAll(List.of("random", "common", "uncommon", "rare", "epic", "legendary", "start", "stop", "spawn"));
                }
                return filter(out, args[1]);
            }
            if (args[0].equalsIgnoreCase("stats")) {
                for (Player p : Bukkit.getOnlinePlayers()) out.add(p.getName());
                return filter(out, args[1]);
            }
            if (args[0].equalsIgnoreCase("top")) {
                out.addAll(List.of("snow", "grinch", "treasures", "kills"));
                return filter(out, args[1]);
            }
            if (args[0].equalsIgnoreCase("admin") && sender.hasPermission("newyear.admin")) {
                out.addAll(List.of("status", "start", "stop", "reload"));
                return filter(out, args[1]);
            }
        }
        return out;
    }

    private List<String> filter(List<String> list, String prefix) {
        List<String> res = new ArrayList<>();
        for (String s : list) if (s.toLowerCase().startsWith(prefix.toLowerCase())) res.add(s);
        return res;
    }
}
