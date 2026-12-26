package ru.example.newyear.hook;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import ru.example.newyear.NewYearPlugin;

import java.util.Locale;

public final class NewYearPlaceholderExpansion extends PlaceholderExpansion {
    private final NewYearPlugin plugin;

    public NewYearPlaceholderExpansion(NewYearPlugin plugin) {
        this.plugin = plugin;
    }

    @Override public @NotNull String getIdentifier() { return "newyear"; }
    @Override public @NotNull String getAuthor() { return "mark213364"; }
    @Override public @NotNull String getVersion() { return plugin.getDescription().getVersion(); }
    @Override public boolean persist() { return true; }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null || player.getUniqueId() == null) return "";
        var progress = plugin.getProgressManager();
        var uuid = player.getUniqueId();
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "kills" -> String.valueOf(progress.getStat(uuid, "kills"));
            case "grinch_kills" -> String.valueOf(progress.getStat(uuid, "grinch_kills"));
            case "treasures" -> String.valueOf(progress.getStat(uuid, "treasures"));
            case "snow_joins" -> String.valueOf(progress.getStat(uuid, "snow_joins"));
            case "snow_hits" -> {
                Player online = player.getPlayer();
                yield online == null ? String.valueOf(progress.getStat(uuid, "snow_hits"))
                        : String.valueOf(plugin.getSnowFightManager().getHits(online));
            }
            case "prestige" -> String.valueOf(progress.getPrestige(uuid));
            case "title" -> progress.getTitle(uuid);
            default -> null;
        };
    }
}
