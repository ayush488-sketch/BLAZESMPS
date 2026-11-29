package com.ayush.blazesmp.command;

import com.ayush.blazesmp.BLAZESMPS;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class CoinflipCommand implements CommandExecutor, Listener {

    private static final String MAIN_GUI_TITLE = "§8Coinflip Lobby";
    private static final String MATCH_GUI_PREFIX = "§8Coinflip vs §e";

    private final BLAZESMPS plugin;
    private final Map<UUID, Double> activeBets = new ConcurrentHashMap<>();
    private final Random random = new Random();

    public CoinflipCommand(BLAZESMPS plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can execute this command.");
            return true;
        }

        Economy econ = plugin.getEconomy();
        if (econ == null) {
            player.sendMessage("§cVault economy provider is not available.");
            return true;
        }

        if (args.length == 0) {
            openLobbyGui(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("add")) {
            if (args.length < 2) {
                player.sendMessage("§cUsage: /coinflip add <amount>");
                return true;
            }
            if (activeBets.containsKey(player.getUniqueId())) {
                player.sendMessage("§cYou already have an active coinflip! Use /cf refund first.");
                return true;
            }
            double amount;
            try {
                amount = Double.parseDouble(args[1]);
            } catch (NumberFormatException e) {
                player.sendMessage("§cPlease enter a valid amount.");
                return true;
            }
            if (amount <= 0) {
                player.sendMessage("§cBet amount must be greater than zero.");
                return true;
            }
            if (!econ.has(player, amount)) {
                player.sendMessage("§cYou do not have enough balance.");
                return true;
            }
            econ.withdrawPlayer(player, amount);
            activeBets.put(player.getUniqueId(), amount);
            player.sendMessage("§aCreated a coinflip bet of §e$" + amount + "§a. Use §e/cf §ato view active flips.");
            return true;
        }

        if (sub.equals("refund")) {
            Double bet = activeBets.remove(player.getUniqueId());
            if (bet == null) {
                player.sendMessage("§cYou do not have an active coinflip to refund.");
                return true;
            }
            econ.depositPlayer(player, bet);
            player.sendMessage("§aRefunded your §e$" + bet + " §acoinflip bet.");
            return true;
        }

        openLobbyGui(player);
        return true;
    }

    private void openLobbyGui(Player viewer) {
        Inventory gui = Bukkit.createInventory(null, 54, MAIN_GUI_TITLE);
        int slot = 0;

        for (Map.Entry<UUID, Double> entry : activeBets.entrySet()) {
            if (slot >= 54) break;
            if (entry.getKey().equals(viewer.getUniqueId())) continue;

            OfflinePlayer creator = Bukkit.getOfflinePlayer(entry.getKey());
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) head.getItemMeta();
            if (meta != null) {
                meta.setOwningPlayer(creator);
                String name = creator.getName() != null ? creator.getName() : "Player";
                meta.setDisplayName("§e" + name);
                meta.setLore(List.of(
                        "§7Bet: §a$" + entry.getValue(),
                        "§eClick to view Accept/Decline options"
                ));
                head.setItemMeta(meta);
            }
            gui.setItem(slot++, head);
        }

        viewer.openInventory(gui);
    }

    private void openMatchPrompt(Player challenger, UUID hostId, double bet) {
        OfflinePlayer host = Bukkit.getOfflinePlayer(hostId);
        String hostName = host.getName() != null ? host.getName() : "Player";

        Inventory gui = Bukkit.createInventory(null, 27, MATCH_GUI_PREFIX + hostName);

        ItemStack info = new ItemStack(Material.PAPER);
        ItemMeta iMeta = info.getItemMeta();
        if (iMeta != null) {
            iMeta.setDisplayName("§6Playername: §e" + hostName);
            iMeta.setLore(List.of("§7Bet: §a$" + bet, "§7Win Chance: §e50%"));
            info.setItemMeta(iMeta);
        }

        ItemStack accept = new ItemStack(Material.LIME_WOOL);
        ItemMeta aMeta = accept.getItemMeta();
        if (aMeta != null) {
            aMeta.setDisplayName("§a§lAccept");
            accept.setItemMeta(aMeta);
        }

        ItemStack decline = new ItemStack(Material.RED_WOOL);
        ItemMeta dMeta = decline.getItemMeta();
        if (dMeta != null) {
            dMeta.setDisplayName("§c§lDecline");
            decline.setItemMeta(dMeta);
        }

        gui.setItem(11, accept);
        gui.setItem(13, info);
        gui.setItem(15, decline);
        challenger.openInventory(gui);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();

        if (title.equals(MAIN_GUI_TITLE)) {
            event.setCancelled(true);
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() != Material.PLAYER_HEAD) return;
            SkullMeta meta = (SkullMeta) clicked.getItemMeta();
            if (meta == null || meta.getOwningPlayer() == null) return;

            UUID hostId = meta.getOwningPlayer().getUniqueId();
            Double bet = activeBets.get(hostId);
            if (bet == null) {
                player.sendMessage("§cThis coinflip is no longer available.");
                player.closeInventory();
                return;
            }
            openMatchPrompt(player, hostId, bet);
            return;
        }

        if (title.startsWith(MATCH_GUI_PREFIX)) {
            event.setCancelled(true);
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getType() == Material.AIR) return;

            String hostName = title.substring(MATCH_GUI_PREFIX.length()).trim();
            player.closeInventory();

            if (clicked.getType() == Material.RED_WOOL) {
                player.sendMessage("§cCoinflip declined.");
                return;
            }

            if (clicked.getType() == Material.LIME_WOOL) {
                OfflinePlayer host = Bukkit.getOfflinePlayer(hostName);
                Double bet = activeBets.remove(host.getUniqueId());
                if (bet == null) {
                    player.sendMessage("§cThis coinflip has already ended or been refunded.");
                    return;
                }

                Economy econ = plugin.getEconomy();
                if (!econ.has(player, bet)) {
                    activeBets.put(host.getUniqueId(), bet);
                    player.sendMessage("§cYou do not have enough balance to match §e$" + bet + "§c.");
                    return;
                }

                econ.withdrawPlayer(player, bet);
                double totalPot = bet * 2.0;

                boolean hostWins = random.nextBoolean();
                OfflinePlayer winner = hostWins ? host : player;
                OfflinePlayer loser = hostWins ? player : host;

                econ.depositPlayer(winner, totalPot);

                String winName = winner.getName() != null ? winner.getName() : "Player";
                String loseName = loser.getName() != null ? loser.getName() : "Player";

                Bukkit.broadcastMessage("§6§l" + winName + " has won the coinflip");
                Bukkit.broadcastMessage("§eBet: §a$" + bet);
                Bukkit.broadcastMessage("§eWinner: §a" + winName);
                Bukkit.broadcastMessage("§eLoser: §c" + loseName);
                Bukkit.broadcastMessage("§eMoney won: §a$" + totalPot);
            }
        }
    }
                  }
                                 
