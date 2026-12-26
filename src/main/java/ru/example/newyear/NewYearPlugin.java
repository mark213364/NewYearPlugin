package ru.example.newyear;

import org.bukkit.plugin.java.JavaPlugin;
import ru.example.newyear.gui.ArtifactGUI;\nimport ru.example.newyear.gui.ExchangeGUI;
import ru.example.newyear.gui.RouletteGUI;
import ru.example.newyear.listeners.*;
import ru.example.newyear.util.TextUtil;

public class NewYearPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private GiftManager giftManager;
    private SantaBagManager santaBagManager;
    private PlayerDataManager playerDataManager;
    private RouletteManager rouletteManager;
    private ExchangeGUI exchangeGUI;
    private RouletteGUI rouletteGUI;
    private SnowFightManager snowFightManager;
    private TreasureHuntManager treasureHuntManager;\n    private ArtifactManager artifactManager;\n    private ArtifactGUI artifactGUI;

    @Override
    public void onEnable() {
        TextUtil.init(this);
        configManager = new ConfigManager(this);
        playerDataManager = new PlayerDataManager(this);
        giftManager = new GiftManager(this);
        santaBagManager = new SantaBagManager(this);
        rouletteManager = new RouletteManager(this);
        exchangeGUI = new ExchangeGUI(this);
        rouletteGUI = new RouletteGUI(this);
        snowFightManager = new SnowFightManager(this);
        treasureHuntManager = new TreasureHuntManager(this);\n        artifactManager = new ArtifactManager(this);\n        artifactGUI = new ArtifactGUI(this);

        getServer().getPluginManager().registerEvents(new MobListener(this), this);
        getServer().getPluginManager().registerEvents(new GiftProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new SantaBagListener(this), this);
        getServer().getPluginManager().registerEvents(new GUIListener(this), this);
        getServer().getPluginManager().registerEvents(new SnowFightListener(this), this);
        getServer().getPluginManager().registerEvents(new TreasureHuntListener(this), this);

        CommandHandler cmd = new CommandHandler(this);
        getCommand("newyear").setExecutor(cmd);
        getCommand("newyear").setTabCompleter(cmd);

        snowFightManager.start();
        treasureHuntManager.start();

        getLogger().info("NewYearPlugin enabled!");
    }

    public void reloadGuiManagers() {
        exchangeGUI = new ExchangeGUI(this);
        rouletteGUI = new RouletteGUI(this);
    }

    @Override
    public void onDisable() {
        if (snowFightManager != null) snowFightManager.stop();
        if (treasureHuntManager != null) treasureHuntManager.stop();\n        if (artifactManager != null) artifactManager.stop();
        getLogger().info("NewYearPlugin disabled.");
    }

    public ConfigManager getConfigManager() { return configManager; }
    public GiftManager getGiftManager() { return giftManager; }
    public SantaBagManager getSantaBagManager() { return santaBagManager; }
    public PlayerDataManager getPlayerDataManager() { return playerDataManager; }
    public RouletteManager getRouletteManager() { return rouletteManager; }
    public ExchangeGUI getExchangeGUI() { return exchangeGUI; }
    public RouletteGUI getRouletteGUI() { return rouletteGUI; }
    public SnowFightManager getSnowFightManager() { return snowFightManager; }
    public TreasureHuntManager getTreasureHuntManager() { return treasureHuntManager; }\n    public ArtifactManager getArtifactManager() { return artifactManager; }\n    public ArtifactGUI getArtifactGUI() { return artifactGUI; }
}
