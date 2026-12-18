package ru.example.newyear;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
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
            case "reload" -> {
                if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                plugin.getConfigManager().reload();
                plugin.getRouletteManager().loadRewards();
                plugin.getSnowFightManager().start();
                sender.sendMessage("§a[NewYearPlugin] Конфиги перезагружены!");
            }
            case "snow" -> {
                if (args.length < 2) {
                    sender.sendMessage("§eИспользование: /" + label + " snow join");
                    return true;
                }
                if (args[1].equalsIgnoreCase("join")) {
                    if (sender instanceof Player p) plugin.getSnowFightManager().joinArena(p);
                    else sender.sendMessage("§cТолько для игроков.");
                }
            }
            case "event" -> {
                if (args.length < 2) {
                    sender.sendMessage("§eИспользование: /" + label + " event delay|start|stop");
                    return true;
                }
                if (args[1].equalsIgnoreCase("delay")) {
                    long sec = plugin.getSnowFightManager().getDelaySeconds();
                    sender.sendMessage("§aДо следующего ивента: §e" + (sec < 0 ? "не запланирован" : format(sec)));
                    return true;
                }
                if (args[1].equalsIgnoreCase("start")) {
                    if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                    plugin.getSnowFightManager().start();
                    sender.sendMessage("§aИвент перезапущен.");
                }
                if (args[1].equalsIgnoreCase("stop")) {
                    if (!sender.hasPermission("newyear.admin")) return noPerm(sender);
                    plugin.getSnowFightManager().stop();
                    sender.sendMessage("§cИвент остановлен.");
                }
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6--- NewYear ---");
        sender.sendMessage("§e/ny event delay §7— время до ивента");
        sender.sendMessage("§e/ny snow join §7— телепорт на арену");
        if (sender.hasPermission("newyear.admin")) {
            sender.sendMessage("§e/ny reload §7— перезагрузить конфиги");
            sender.sendMessage("§e/ny event start|stop §7— запуск/остановка ивента");
        }
    }

    private boolean noPerm(CommandSender sender) {
        sender.sendMessage("§cНедостаточно прав.");
        return true;
    }

    private String format(long sec) {
        long m = sec / 60;
        long s = sec % 60;
        return m + " мин " + s + " сек";
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            out.add("event");
            out.add("snow");
            if (sender.hasPermission("newyear.admin")) out.add("reload");
            return filter(out, args[0]);
        }
        if (args.length == 2) {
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
        }
        return out;
    }

    private List<String> filter(List<String> list, String prefix) {
        List<String> res = new ArrayList<>();
        for (String s : list) if (s.toLowerCase().startsWith(prefix.toLowerCase())) res.add(s);
        return res;
    }
}
