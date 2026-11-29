package com.ayush.blazesmp.command;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.manager.LandManager;
import com.ayush.blazesmp.model.LandData;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public class BankCommand implements CommandExecutor {

    private final BLAZESMPS plugin;
    private final LandManager landManager;

    public BankCommand(BLAZESMPS plugin, LandManager landManager) {
        this.plugin = plugin;
        this.landManager = landManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can execute this command.");
            return true;
        }

        if (!plugin.getConfig().getBoolean("lands.bank-enabled", true)) {
            player.sendMessage("§cLand bank is currently disabled.");
            return true;
        }

        Economy econ = plugin.getEconomy();
        if (econ == null) {
            player.sendMessage("§cVault economy provider is not available.");
            return true;
        }

        if (args.length < 2) {
            player.sendMessage("§cUsage: /bank add <amount> or /bank take <amount>");
            return true;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[1]);
        } catch (NumberFormatException e) {
            player.sendMessage("§cPlease enter a valid number.");
            return true;
        }

        if (amount <= 0) {
            player.sendMessage("§cAmount must be greater than zero.");
            return true;
        }

        LandData land = landManager.getLandAt(player.getLocation());
        if (land == null || !land.hasAccess(player.getUniqueId())) {
            List<LandData> accessible = landManager.getAccessibleLands(player.getUniqueId());
            land = accessible.isEmpty() ? null : accessible.get(0);
        }

        if (land == null) {
            player.sendMessage("§cYou do not have access to any land.");
            return true;
        }

        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("add")) {
            if (!econ.has(player, amount)) {
                player.sendMessage("§cYou do not have enough balance.");
                return true;
            }
            econ.withdrawPlayer(player, amount);
            land.setBankBalance(land.getBankBalance() + amount);
            landManager.saveLands();
            player.sendMessage("§aDeposited §e$" + amount + " §ainto land bank §e" + land.getName() + "§a. New balance: §e$" + land.getBankBalance());
        } else if (action.equals("take")) {
            if (land.getBankBalance() < amount) {
                player.sendMessage("§cInsufficient land bank balance. Available: §e$" + land.getBankBalance());
                return true;
            }
            land.setBankBalance(land.getBankBalance() - amount);
            econ.depositPlayer(player, amount);
            landManager.saveLands();
            player.sendMessage("§aWithdrew §e$" + amount + " §afrom land bank. Remaining balance: §e$" + land.getBankBalance());
        } else {
            player.sendMessage("§cUsage: /bank add <amount> or /bank take <amount>");
        }
        return true;
    }
                                              }
                  
