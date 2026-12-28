package ru.example.newyear;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;

public final class SnowCoinCommand implements CommandExecutor, TabCompleter {
    private final NewYearPlugin plugin;

    public SnowCoinCommand(NewYearPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("balance")) {
            if (args.length >= 2 && sender.hasPermission("newyear.admin")) {
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
                sender.sendMessage("§b❄ Баланс " + target.getName() + ": §f" + format(plugin.getSnowCoinManager().getBalance(target)));
                return true;
            }
            if (!(sender instanceof Player player)) { sender.sendMessage("§cИспользование: /snowcoin balance <игрок>"); return true; }
            player.sendMessage("§b❄ Ваш баланс: §f" + format(plugin.getSnowCoinManager().getBalance(player.getUniqueId())));
            return true;
        }
        if (args[0].equalsIgnoreCase("pay")) {
            if (!(sender instanceof Player player) || args.length != 3) {
                sender.sendMessage("§eИспользование: /snowcoin pay <игрок> <сумма>");
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[1]);
            long amount;
            try { amount = Long.parseLong(args[2]); } catch (NumberFormatException ex) { amount = -1; }
            if (target == null) { player.sendMessage("§cИгрок должен быть онлайн."); return true; }
            if (amount <= 0) { player.sendMessage("§cСумма должна быть положительным числом."); return true; }
            if (!plugin.getSnowCoinManager().transfer(player, target, amount)) {
                player.sendMessage("§cНедостаточно Снегокоинов или неверный перевод.");
                return true;
            }
            player.sendMessage("§aВы перевели " + format(amount) + " ❄ игроку " + target.getName());
            target.sendMessage("§aВы получили " + format(amount) + " ❄ от " + player.getName());
            return true;
        }
        if (args[0].equalsIgnoreCase("top")) {
            sender.sendMessage("§6✦ Топ Снегокоинов ✦");
            int rank = 1;
            for (var row : plugin.getSnowCoinManager().getTopBalances(10)) {
                String name;
                try { name = Bukkit.getOfflinePlayer(java.util.UUID.fromString(row.getKey())).getName(); }
                catch (IllegalArgumentException ex) { name = "Неизвестно"; }
                sender.sendMessage("§e#" + rank++ + " §f" + (name == null ? "Неизвестно" : name)
                        + " §7— §b" + format(row.getValue()) + " ❄");
            }
            return true;
        }
        if (sender.hasPermission("newyear.admin") && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("take") || args[0].equalsIgnoreCase("set")) && args.length == 3) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
            long amount;
            try { amount = Long.parseLong(args[2]); } catch (NumberFormatException ex) { amount = -1; }
            if (amount < 0 || (!target.hasPlayedBefore() && !target.isOnline())) { sender.sendMessage("§cНеверный игрок или сумма."); return true; }
            var manager = plugin.getSnowCoinManager();
            if (args[0].equalsIgnoreCase("give")) manager.deposit(target.getUniqueId(), amount, "выдано администратором");
            else if (args[0].equalsIgnoreCase("take")) {
                if (!manager.withdraw(target.getUniqueId(), amount, "снято администратором")) { sender.sendMessage("§cНедостаточно средств."); return true; }
            } else {
                long current = manager.getBalance(target.getUniqueId());
                if (amount > current) manager.deposit(target.getUniqueId(), amount - current, "установлен баланс");
                else if (amount < current) manager.withdraw(target.getUniqueId(), current - amount, "установлен баланс");
            }
            sender.sendMessage("§aБаланс " + target.getName() + " обновлён.");
            return true;
        }
        sender.sendMessage("§e/snowcoin balance [игрок] | pay <игрок> <сумма> | top");
        if (sender.hasPermission("newyear.admin")) sender.sendMessage("§7/snowcoin give|take|set <игрок> <сумма>");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return sender.hasPermission("newyear.admin")
                ? List.of("balance", "pay", "top", "give", "take", "set")
                : List.of("balance", "pay", "top");
        if (args.length == 2 && (args[0].equalsIgnoreCase("pay") || sender.hasPermission("newyear.admin")))
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).toList();
        return List.of();
    }

    private String format(long value) { return String.format("%,d", value); }
}
