package ru.example.newyear;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;

public class CommandHandler implements CommandExecutor {
    private final NewYearPlugin plugin;

    public CommandHandler(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("newyear.admin")) {
            sender.sendMessage("§cУ вас нет прав для этой команды.");
            return true;
        }

        if (args.length == 0) {
            sender.sendMessage("§eИспользование: /" + label + " reload");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            plugin.getConfigManager().reload();
            plugin.getRouletteManager().loadRewards();
            sender.sendMessage("§a[NewYearPlugin] Конфиги перезагружены!");
            return true;
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("snow") && args[1].equalsIgnoreCase("join")) {
            if (sender instanceof Player p) {
            plugin.getSnowFightManager().joinArena(p);
        }
            return true;
}

        sender.sendMessage("§eИспользование: /" + label + " reload");
        return true;
    }
}
