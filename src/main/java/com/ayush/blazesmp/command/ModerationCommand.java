package com.ayush.blazesmp.command;

import com.ayush.blazesmp.manager.ModerationManager;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.Locale;

public class ModerationCommand implements CommandExecutor {

    private final ModerationManager modManager;

    public ModerationCommand(ModerationManager modManager) {
        this.modManager = modManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String cmd = command.getName().toLowerCase(Locale.ROOT);
        String staffName = sender.getName();

        switch (cmd) {
            case "ban" -> {
                if (!sender.hasPermission("blazesmp.admin.ban") && !sender.isOp()) {
                    sender.sendMessage("§cYou do not have permission to use /ban.");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /ban <playername> <reason> <duration|perm>");
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
                String durationStr = args[args.length - 1];
                String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1));
                long expiry = ModerationManager.parseDurationMillis(durationStr);
                String formattedDur = ModerationManager.formatDuration(expiry);

                modManager.banPlayer(target.getUniqueId(), reason, expiry);
                broadcastAlert("Ban Alert", target.getName() != null ? target.getName() : args[0], staffName, reason, formattedDur);

                Player online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null) {
                    online.kickPlayer("§cYou are banned!\n§7By: §f" + staffName + "\n§7Reason: §f" + reason + "\n§7Duration: §f" + formattedDur);
                }
            }
            case "mute" -> {
                if (!sender.hasPermission("blazesmp.admin.mute") && !sender.isOp()) {
                    sender.sendMessage("§cYou do not have permission to use /mute.");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /mute <playername> <reason> <duration|perm>");
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
                String durationStr = args[args.length - 1];
                String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1));
                long expiry = ModerationManager.parseDurationMillis(durationStr);
                String formattedDur = ModerationManager.formatDuration(expiry);

                modManager.mutePlayer(target.getUniqueId(), reason, expiry);
                broadcastAlert("Mute Alert", target.getName() != null ? target.getName() : args[0], staffName, reason, formattedDur);
            }
            case "ban-ip" -> {
                if (!sender.hasPermission("blazesmp.admin.banip") && !sender.isOp()) {
                    sender.sendMessage("§cYou do not have permission to use /ban-ip.");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /ban-ip <playername|ip> <reason> <duration|perm>");
                    return true;
                }
                String targetInput = args[0];
                String durationStr = args[args.length - 1];
                String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1));
                long expiry = ModerationManager.parseDurationMillis(durationStr);
                String formattedDur = ModerationManager.formatDuration(expiry);

                String ipToBan = resolveIp(targetInput);
                if (ipToBan == null) {
                    sender.sendMessage("§cPlayer is not online or a valid IP address was not provided.");
                    return true;
                }

                modManager.banIp(ipToBan, reason, expiry);
                broadcastAlert("IP Ban Alert", targetInput + " (" + ipToBan + ")", staffName, reason, formattedDur);

                for (Player p : Bukkit.getOnlinePlayers()) {
                    String pip = getPlayerIp(p);
                    if (ipToBan.equals(pip)) {
                        p.kickPlayer("§cYour IP is banned!\n§7By: §f" + staffName + "\n§7Reason: §f" + reason + "\n§7Duration: §f" + formattedDur);
                    }
                }
            }
            case "mute-ip" -> {
                if (!sender.hasPermission("blazesmp.admin.muteip") && !sender.isOp()) {
                    sender.sendMessage("§cYou do not have permission to use /mute-ip.");
                    return true;
                }
                if (args.length < 3) {
                    sender.sendMessage("§cUsage: /mute-ip <playername|ip> <reason> <duration|perm>");
                    return true;
                }
                String targetInput = args[0];
                String durationStr = args[args.length - 1];
                String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length - 1));
                long expiry = ModerationManager.parseDurationMillis(durationStr);
                String formattedDur = ModerationManager.formatDuration(expiry);

                String ipToMute = resolveIp(targetInput);
                if (ipToMute == null) {
                    sender.sendMessage("§cPlayer is not online or a valid IP address was not provided.");
                    return true;
                }

                modManager.muteIp(ipToMute, reason, expiry);
                broadcastAlert("IP Mute Alert", targetInput + " (" + ipToMute + ")", staffName, reason, formattedDur);
            }
            case "warn" -> {
                if (!sender.hasPermission("blazesmp.admin.warn") && !sender.isOp()) {
                    sender.sendMessage("§cYou do not have permission to use /warn.");
                    return true;
                }
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /warn <playername> <reason>");
                    return true;
                }
                OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
                String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length));
                int count = modManager.addWarning(target.getUniqueId(), reason);
                String targetName = target.getName() != null ? target.getName() : args[0];

                broadcastAlert("Warn Alert", targetName, staffName, reason, "Warning #" + count);

                Player online = Bukkit.getPlayer(target.getUniqueId());
                if (online != null) {
                    online.sendMessage("§cYou have received a warning. Reason: §f" + reason + " §7(Total: " + count + ")");
                }
            }
        }
        return true;
    }

    private void broadcastAlert(String title, String playerName, String by, String reason, String duration) {
        Bukkit.broadcastMessage("§4§l" + title);
        Bukkit.broadcastMessage("§cPlayer: §f" + playerName);
        Bukkit.broadcastMessage("§cBy: §f" + by);
        Bukkit.broadcastMessage("§cReason: §f" + reason);
        Bukkit.broadcastMessage("§cDuration: §f" + duration);
    }

    private String resolveIp(String input) {
        Player online = Bukkit.getPlayerExact(input);
        if (online != null) {
            return getPlayerIp(online);
        }
        if (input.matches("\\d+\\.\\d+\\.\\d+\\.\\d+")) {
            return input;
        }
        return null;
    }

    private String getPlayerIp(Player player) {
        InetSocketAddress addr = player.getAddress();
        if (addr == null || addr.getAddress() == null) return null;
        return addr.getAddress().getHostAddress();
    }
                    }
                  
