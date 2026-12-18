package ru.example.newyear;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class CommandHandler implements CommandExecutor {
    private final NewYearPlugin plugin;

    public CommandHandler(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sender.sendMessage("§eИспользование: /" + label + " reload | snow join");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("newyear.admin")) {
                sender.sendMessage("§cУ вас нет прав для этой команды.");
                return true;
            }
            plugin.getConfigManager().reload();
            plugin.getRouletteManager().loadRewards();
            plugin.getSnowFightManager().start();
            sender.sendMessage("§a[NewYearPlugin] Конфиги перезагружены!");
            return true;
        }

        if (args[0].equalsIgnoreCase("snow") && args.length >= 2 && args[1].equalsIgnoreCase("join")) {
            if (sender instanceof Player p) {
                plugin.getSnowFightManager().joinArena(p);
            } else {
                sender.sendMessage("§cТолько для игроков.");
            }
            return true;
        }

        sender.sendMessage("§eИспользование: /" + label + " reload | snow join");
        return true;
    }
}
