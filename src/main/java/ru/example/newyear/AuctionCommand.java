package ru.example.newyear;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public final class AuctionCommand implements CommandExecutor, TabCompleter {
    private final NewYearPlugin plugin;
    public AuctionCommand(NewYearPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) { sender.sendMessage("§cТолько для игроков."); return true; }
        if (args.length == 0) { plugin.getAuctionManager().open(player, 0, "Все"); return true; }
        if (args[0].equalsIgnoreCase("sell") && args.length == 2) {
            long price;
            try { price = Long.parseLong(args[1]); } catch (NumberFormatException ex) { price = -1; }
            if (!plugin.getAuctionManager().sell(player, price)) player.sendMessage("§cНе удалось выставить предмет. Проверьте цену, предмет в руке и лимит лотов.");
            return true;
        }
        if (args[0].equalsIgnoreCase("mine")) { plugin.getAuctionManager().openMine(player, 0); return true; }
        player.sendMessage("§e/ah — открыть аукцион");
        player.sendMessage("§e/ah sell <цена> — выставить предмет из основной руки");
        player.sendMessage("§e/ah mine — мои лоты");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return args.length == 1 ? List.of("sell", "mine") : List.of();
    }
}
