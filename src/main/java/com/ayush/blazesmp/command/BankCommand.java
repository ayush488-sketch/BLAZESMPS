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
            sender.sendMessage(plugin.msg("only-players", "&cOnly players can execute this command."));
            return true;
        }

        if (!plugin.getConfig().getBoolean("lands.bank-enabled", true)) {
            player.sendMessage(plugin.msg("bank-disabled", "&cLand bank is currently disabled."));
            return true;
        }

        Economy econ = plugin.getEconomy();
        if (econ == null) {
            player.sendMessage(plugin.msg("bank-no-vault", "&cVault economy provider is not available."));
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
            player.sendMessage(plugin.msg("no-land-access", "&cYou do not have access to any land."));
            return true;
        }

        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("add")) {
            if (!econ.has(player, amount)) {
                player.sendMessage(plugin.msg("bank-not-enough-money", "&cYou do not have enough balance."));
                return true;
            }
            econ.withdrawPlayer(player, amount);
            land.setBankBalance(land.getBankBalance() + amount);
            landManager.saveLands();
            player.sendMessage(plugin.msg("bank-deposited", "&aDeposited &e$%amount% &ainto land bank &e%land%&a. New balance: &e$%balance%")
                    .replace("%amount%", String.valueOf(amount))
                    .replace("%land%", land.getName())
                    .replace("%balance%", String.valueOf(land.getBankBalance())));
        } else if (action.equals("take")) {
            if (land.getBankBalance() < amount) {
                player.sendMessage(plugin.msg("bank-insufficient-funds", "&cInsufficient land bank balance. Available: &e$%balance%")
                        .replace("%balance%", String.valueOf(land.getBankBalance())));
                return true;
            }
            land.setBankBalance(land.getBankBalance() - amount);
            econ.depositPlayer(player, amount);
            landManager.saveLands();
            player.sendMessage(plugin.msg("bank-withdrawn", "&aWithdrew &e$%amount% &afrom land bank. Remaining balance: &e$%balance%")
                    .replace("%amount%", String.valueOf(amount))
                    .replace("%balance%", String.valueOf(land.getBankBalance())));
        } else {
            player.sendMessage("§cUsage: /bank add <amount> or /bank take <amount>");
        }
        return true;
    }
                }
        
