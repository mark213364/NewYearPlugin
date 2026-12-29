package ru.example.newyear;

import org.bukkit.plugin.java.JavaPlugin;

import ru.example.newyear.gui.ArtifactGUI;
import ru.example.newyear.gui.EnchantmentGUI;
import ru.example.newyear.gui.ExchangeGUI;
import ru.example.newyear.gui.GoldenRouletteGUI;
import ru.example.newyear.gui.HubGUI;
import ru.example.newyear.gui.AdminItemsGUI;
import ru.example.newyear.gui.RouletteGUI;
import ru.example.newyear.listeners.*;
import ru.example.newyear.hook.NewYearPlaceholderExpansion;

public class NewYearPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private GiftManager giftManager;
    private SantaBagManager santaBagManager;
    private PlayerDataManager playerDataManager;
    private RouletteManager rouletteManager;
    private ExchangeGUI exchangeGUI;
    private RouletteGUI rouletteGUI;
    private SnowFightManager snowFightManager;
    private TreasureHuntManager treasureHuntManager;
    private ArtifactManager artifactManager;
    private ArtifactGUI artifactGUI;
    private ProgressManager progressManager;
    private GoldenGiftManager goldenGiftManager;
    private GoldenRouletteGUI goldenRouletteGUI;
    private GrinchManager grinchManager;
    private HubGUI hubGUI;
    private WinterWeatherManager winterWeatherManager;
    private CustomEnchantmentManager customEnchantmentManager;
    private EnchantmentGUI enchantmentGUI;
    private PotionManager potionManager;
    private TierTntManager tierTntManager;
    private HolidayBossManager holidayBossManager;
    private NewYearPassManager newYearPassManager;
    private SnowCoinManager snowCoinManager;
    private AuctionManager auctionManager;
    private SidebarManager sidebarManager;
    private AdminItemsGUI adminItemsGUI;
    private WinterConsumablesManager winterConsumablesManager;
    private WinterTraderManager winterTraderManager;
    private PlayerUtilityManager playerUtilityManager;

    @Override
    public void onEnable() {
        configManager = new ConfigManager(this);
        snowCoinManager = new SnowCoinManager(this);
        playerDataManager = new PlayerDataManager(this);
        potionManager = new PotionManager(this);
        giftManager = new GiftManager(this);
        santaBagManager = new SantaBagManager(this);
        rouletteManager = new RouletteManager(this);
        exchangeGUI = new ExchangeGUI(this);
        rouletteGUI = new RouletteGUI(this);
        snowFightManager = new SnowFightManager(this);
        treasureHuntManager = new TreasureHuntManager(this);
        artifactManager = new ArtifactManager(this);
        artifactGUI = new ArtifactGUI(this);
        newYearPassManager = new NewYearPassManager(this);
        progressManager = new ProgressManager(this);
        holidayBossManager = new HolidayBossManager(this);
        goldenGiftManager = new GoldenGiftManager(this);
        goldenRouletteGUI = new GoldenRouletteGUI(this);
        grinchManager = new GrinchManager(this);
        hubGUI = new HubGUI(this);
        adminItemsGUI = new AdminItemsGUI(this);
        winterConsumablesManager = new WinterConsumablesManager(this);
        winterTraderManager = new WinterTraderManager(this);
        winterWeatherManager = new WinterWeatherManager(this);
        customEnchantmentManager = new CustomEnchantmentManager(this);
        enchantmentGUI = new EnchantmentGUI(this);
        tierTntManager = new TierTntManager(this);
        auctionManager = new AuctionManager(this);
        sidebarManager = new SidebarManager(this);
        playerUtilityManager = new PlayerUtilityManager(this);

        getServer().getPluginManager().registerEvents(playerUtilityManager, this);
        getServer().getPluginManager().registerEvents(new MobListener(this), this);
        getServer().getPluginManager().registerEvents(new CombatTagListener(), this);
        getServer().getPluginManager().registerEvents(progressManager, this);
        getServer().getPluginManager().registerEvents(auctionManager, this);
        getServer().getPluginManager().registerEvents(winterConsumablesManager, this);
        getServer().getPluginManager().registerEvents(winterTraderManager, this);
        getServer().getPluginManager().registerEvents(sidebarManager, this);
        getServer().getPluginManager().registerEvents(new GiftProtectionListener(this), this);
        getServer().getPluginManager().registerEvents(new SantaBagListener(this), this);
        getServer().getPluginManager().registerEvents(new GUIListener(this), this);
        getServer().getPluginManager().registerEvents(new SnowFightListener(this), this);
        getServer().getPluginManager().registerEvents(new TreasureHuntListener(this), this);
        getServer().getPluginManager().registerEvents(artifactManager, this);
        getServer().getPluginManager().registerEvents(goldenGiftManager, this);
        getServer().getPluginManager().registerEvents(grinchManager, this);
        getServer().getPluginManager().registerEvents(holidayBossManager, this);
        getServer().getPluginManager().registerEvents(customEnchantmentManager, this);
        getServer().getPluginManager().registerEvents(new AdvancedEnchantmentListener(this), this);
        getServer().getPluginManager().registerEvents(tierTntManager, this);

        CommandHandler cmd = new CommandHandler(this);
        getCommand("newyear").setExecutor(cmd);
        getCommand("newyear").setTabCompleter(cmd);
        AuctionCommand auctionCommand = new AuctionCommand(this);
        getCommand("ah").setExecutor(auctionCommand);
        getCommand("ah").setTabCompleter(auctionCommand);
        SnowCoinCommand snowCoinCommand = new SnowCoinCommand(this);
        getCommand("snowcoin").setExecutor(snowCoinCommand);
        getCommand("snowcoin").setTabCompleter(snowCoinCommand);

        for (String commandName : new String[]{"ec", "sethome", "home", "delhome", "tpa", "tpaccept", "tpacancel", "nick"}) {
            getCommand(commandName).setExecutor(playerUtilityManager);
            getCommand(commandName).setTabCompleter(playerUtilityManager);
        }

        snowFightManager.start();
        treasureHuntManager.start();
        grinchManager.start();
        winterWeatherManager.start();
        sidebarManager.start();
        winterTraderManager.start();

        if (getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new NewYearPlaceholderExpansion(this).register();
            getLogger().info("PlaceholderAPI integration enabled.");
        }

        getLogger().info("NewYearPlugin enabled!");
    }

    public void reloadGuiManagers() {
        exchangeGUI = new ExchangeGUI(this);
        rouletteGUI = new RouletteGUI(this);
    }

    @Override
    public void onDisable() {
        if (snowFightManager != null) snowFightManager.shutdown();
        if (treasureHuntManager != null) treasureHuntManager.shutdown();
        if (artifactManager != null) artifactManager.stop();
        if (customEnchantmentManager != null) customEnchantmentManager.stop();
        if (grinchManager != null) grinchManager.shutdown();
        if (holidayBossManager != null) holidayBossManager.shutdown();
        if (newYearPassManager != null) newYearPassManager.save();
        if (winterWeatherManager != null) winterWeatherManager.stop();
        if (goldenRouletteGUI != null) goldenRouletteGUI.stopAll();
        if (progressManager != null) progressManager.save();
        if (snowCoinManager != null) snowCoinManager.save();
        if (sidebarManager != null) sidebarManager.stop();
        if (winterConsumablesManager != null) winterConsumablesManager.shutdown();
        if (winterTraderManager != null) winterTraderManager.shutdown();
        if (playerUtilityManager != null) playerUtilityManager.saveAll();
    }

    public ConfigManager getConfigManager() { return configManager; }
    public org.bukkit.configuration.file.FileConfiguration getEnchantmentsConfig() { return configManager.getEnchantments(); }
    public org.bukkit.configuration.file.FileConfiguration getPotionsConfig() { return configManager.getPotions(); }
    public PotionManager getPotionManager() { return potionManager; }
    public TierTntManager getTierTntManager() { return tierTntManager; }
    public GiftManager getGiftManager() { return giftManager; }
    public SantaBagManager getSantaBagManager() { return santaBagManager; }
    public PlayerDataManager getPlayerDataManager() { return playerDataManager; }
    public RouletteManager getRouletteManager() { return rouletteManager; }
    public ExchangeGUI getExchangeGUI() { return exchangeGUI; }
    public RouletteGUI getRouletteGUI() { return rouletteGUI; }
    public SnowFightManager getSnowFightManager() { return snowFightManager; }
    public TreasureHuntManager getTreasureHuntManager() { return treasureHuntManager; }
    public ArtifactManager getArtifactManager() { return artifactManager; }
    public ArtifactGUI getArtifactGUI() { return artifactGUI; }
    public ProgressManager getProgressManager() { return progressManager; }
    public GoldenGiftManager getGoldenGiftManager() { return goldenGiftManager; }
    public GoldenRouletteGUI getGoldenRouletteGUI() { return goldenRouletteGUI; }
    public GrinchManager getGrinchManager() { return grinchManager; }
    public HubGUI getHubGUI() { return hubGUI; }
    public WinterWeatherManager getWinterWeatherManager() { return winterWeatherManager; }
    public CustomEnchantmentManager getCustomEnchantmentManager() { return customEnchantmentManager; }
    public EnchantmentGUI getEnchantmentGUI() { return enchantmentGUI; }
    public HolidayBossManager getHolidayBossManager() { return holidayBossManager; }
    public NewYearPassManager getNewYearPassManager() { return newYearPassManager; }
    public SnowCoinManager getSnowCoinManager() { return snowCoinManager; }
    public AuctionManager getAuctionManager() { return auctionManager; }
    public SidebarManager getSidebarManager() { return sidebarManager; }
    public AdminItemsGUI getAdminItemsGUI() { return adminItemsGUI; }
    public WinterConsumablesManager getWinterConsumablesManager() { return winterConsumablesManager; }
    public WinterTraderManager getWinterTraderManager() { return winterTraderManager; }
}