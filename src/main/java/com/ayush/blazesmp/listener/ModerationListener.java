package com.ayush.blazesmp.listener;

import com.ayush.blazesmp.manager.ModerationManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerLoginEvent;

import java.net.InetAddress;

public class ModerationListener implements Listener {

    private final ModerationManager modManager;

    public ModerationListener(ModerationManager modManager) {
        this.modManager = modManager;
    }

    @EventHandler
    public void onPlayerLogin(PlayerLoginEvent event) {
        Player player = event.getPlayer();
        InetAddress addr = event.getAddress();
        String ip = addr != null ? addr.getHostAddress() : null;

        if (modManager.isBanned(player.getUniqueId())) {
            String reason = modManager.getBanReason(player.getUniqueId());
            String dur = ModerationManager.formatDuration(modManager.getBanExpiry(player.getUniqueId()));
            event.disallow(PlayerLoginEvent.Result.KICK_BANNED,
                    "§cYou are banned!\n§7Reason: §f" + reason + "\n§7Duration: §f" + dur);
            return;
        }

        if (ip != null && modManager.isIpBanned(ip)) {
            String reason = modManager.getBanIpReason(ip);
            String dur = ModerationManager.formatDuration(modManager.getBanIpExpiry(ip));
            event.disallow(PlayerLoginEvent.Result.KICK_BANNED,
                    "§cYour IP is banned!\n§7Reason: §f" + reason + "\n§7Duration: §f" + dur);
        }
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String ip = (player.getAddress() != null && player.getAddress().getAddress() != null)
                ? player.getAddress().getAddress().getHostAddress() : null;

        if (modManager.isMuted(player.getUniqueId())) {
            event.setCancelled(true);
            String reason = modManager.getMuteReason(player.getUniqueId());
            String dur = ModerationManager.formatDuration(modManager.getMuteExpiry(player.getUniqueId()));
            player.sendMessage("§cYou are muted! Reason: §f" + reason + " §7| Duration: §f" + dur);
            return;
        }

        if (ip != null && modManager.isIpMuted(ip)) {
            event.setCancelled(true);
            String reason = modManager.getMuteIpReason(ip);
            String dur = ModerationManager.formatDuration(modManager.getMuteIpExpiry(ip));
            player.sendMessage("§cYour IP is muted! Reason: §f" + reason + " §7| Duration: §f" + dur);
        }
    }
          }
          
