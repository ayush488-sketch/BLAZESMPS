package com.ayush.blazesmp;

import com.ayush.blazesmp.command.*;
import com.ayush.blazesmp.listener.LandProtectionListener;
import com.ayush.blazesmp.listener.ModerationListener;
import com.ayush.blazesmp.manager.LandFlyManager;
import com.ayush.blazesmp.manager.LandManager;
import com.ayush.blazesmp.manager.ModerationManager;
import com.ayush.blazesmp.manager.RegionTitleManager;
import com.ayush.blazesmp.placeholder.BlazePlaceholders;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

public final class BLAZESMPS extends JavaPlugin {

    private static BLAZESMPS instance;
    private Economy economy;
    private LandManager landManager;
    private LandFlyManager landFlyManager;
    private RegionTitleManager regionTitleManager;
    private ModerationManager moderationManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        if (!setupEconomy()) {
            getLogger().warning("Vault economy provider not found.");
        }

        this.landManager = new LandManager(this);
        this.landFlyManager = new LandFlyManager(this, landManager);
        this.regionTitleManager = new RegionTitleManager(this);
        this.moderationManager = new ModerationManager(this);

        LandsCommand landsCommand = new LandsCommand(this, landManager, landFlyManager);
        registerCommand("lands", landsCommand);
        registerCommand("settings", landsCommand);
        registerCommand("fly", landsCommand);
        getServer().getPluginManager().registerEvents(landsCommand, this);

        registerCommand("bank", new BankCommand(this, landManager));

        CoinflipCommand coinflipCommand = new CoinflipCommand(this);
        registerCommand("cf", coinflipCommand);
        getServer().getPluginManager().registerEvents(coinflipCommand, this);

        registerCommand("duel", new DuelCommand(this));

        ModerationCommand moderationCommand = new ModerationCommand(moderationManager);
        registerCommand("ban", moderationCommand);
        registerCommand("mute", moderationCommand);
        registerCommand("ban-ip", moderationCommand);
        registerCommand("mute-ip", moderationCommand);
        registerCommand("warn", moderationCommand);

        getServer().getPluginManager().registerEvents(
                new LandProtectionListener(this, landManager, landFlyManager, regionTitleManager), this);
        getServer().getPluginManager().registerEvents(new ModerationListener(moderationManager), this);

        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new BlazePlaceholders(this, landManager).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        getLogger().info("BLAZESMPS v2.1.0 enabled on Paper 26.1.2.");
    }

    @Override
    public void onDisable() {
        if (landFlyManager != null) {
            landFlyManager.shutdown();
        }
        if (landManager != null) {
            landManager.saveLands();
        }
        if (moderationManager != null) {
            moderationManager.save();
        }
        getLogger().info("BLAZESMPS disabled.");
    }

    public String msg(String path, String def) {
        return color(getConfig().getString("messages." + path, def));
    }

    public String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text == null ? "" : text);
    }

    private void registerCommand(String name, org.bukkit.command.CommandExecutor executor) {
        PluginCommand cmd = getCommand(name);
        if (cmd != null) {
            cmd.setExecutor(executor);
        }
    }

    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        economy = rsp.getProvider();
        return economy != null;
    }

    public static BLAZESMPS getInstance() {
        return instance;
    }

    public Economy getEconomy() {
        return economy;
    }

    public LandManager getLandManager() {
        return landManager;
    }

    public ModerationManager getModerationManager() {
        return moderationManager;
    }
    }
            
