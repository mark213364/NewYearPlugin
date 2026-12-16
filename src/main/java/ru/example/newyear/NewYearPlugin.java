package ru.example.newyear;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class NewYearPlugin extends JavaPlugin {

    private PresentManager presentManager;
    private PresentListener presentListener;
    private int globalSaved = 0;

    @Override
    public void onEnable() {
        presentManager = new PresentManager(this);
        presentListener = new PresentListener(this);
        getServer().getPluginManager().registerEvents(presentListener, this);

        getCommand("newyear").setExecutor((sender, cmd, label, args) -> {
            if (!(sender instanceof Player player)) return true;
            if (args.length > 0 && args[0].equalsIgnoreCase("menu")) {
                new PresentMenu(this, player).getInventory();
                player.openInventory(new PresentMenu(this, player).getInventory());
            } else if (args.length > 0 && args[0].equalsIgnoreCase("bag")) {
                player.getInventory().addItem(presentManager.createSantaBag());
            } else {
                player.sendMessage("§6/newyear menu | bag");
            }
            return true;
        });

        getLogger().info("NewYearPlugin включён!");
    }

    public PresentManager getPresentManager() {
        return presentManager;
    }

    public PresentListener getPresentListener() {
        return presentListener;
    }

    public int getGlobalSaved() {
        return globalSaved;
    }

    public void addGlobalSaved(int amount) {
        this.globalSaved += amount;
    }
}
