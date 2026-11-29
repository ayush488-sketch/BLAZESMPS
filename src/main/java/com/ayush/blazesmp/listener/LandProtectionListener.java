package com.ayush.blazesmp.listener;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.manager.LandManager;
import com.ayush.blazesmp.model.LandData;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;

import java.util.Locale;

public class LandProtectionListener implements Listener {

    private final BLAZESMPS plugin;
    private final LandManager landManager;

    public LandProtectionListener(BLAZESMPS plugin, LandManager landManager) {
        this.plugin = plugin;
        this.landManager = landManager;
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)
                || !plugin.getConfig().getBoolean("lands.protection-enabled", true)) return;
        LandData land = landManager.getLandAt(event.getBlock().getLocation());
        if (land != null && !land.hasAccess(event.getPlayer().getUniqueId()) && !event.getPlayer().isOp()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cThis chunk is claimed by §e" + land.getName() + "§c.");
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)
                || !plugin.getConfig().getBoolean("lands.protection-enabled", true)) return;
        LandData land = landManager.getLandAt(event.getBlock().getLocation());
        if (land != null && !land.hasAccess(event.getPlayer().getUniqueId()) && !event.getPlayer().isOp()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cYou cannot place blocks inside claimed land §e" + land.getName() + "§c.");
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)
                || !plugin.getConfig().getBoolean("lands.protection-enabled", true)) return;
        if (event.getClickedBlock() == null) return;
        LandData land = landManager.getLandAt(event.getClickedBlock().getLocation());
        if (land != null && !land.hasAccess(event.getPlayer().getUniqueId()) && !event.getPlayer().isOp()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cYou must be trusted to interact in land §e" + land.getName() + "§c.");
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true) || event.getTo() == null) return;
        if (event.getFrom().getBlockX() >> 4 == event.getTo().getBlockX() >> 4
                && event.getFrom().getBlockZ() >> 4 == event.getTo().getBlockZ() >> 4) {
            return;
        }
        LandData toLand = landManager.getLandAt(event.getTo());
        Player player = event.getPlayer();
        if (toLand != null && toLand.getBanned().contains(player.getUniqueId()) && !player.isOp()) {
            Location safe = event.getFrom();
            player.teleport(safe);
            player.sendMessage("§cYou are banned from land §e" + toLand.getName() + "§c.");
        }
    }

    @EventHandler
    public void onStorageClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        String title = event.getView().getTitle();
        if (!title.startsWith("§8") || !title.contains(" §7- Storage #")) return;

        try {
            String afterPrefix = title.substring(2);
            int sepIndex = afterPrefix.indexOf(" §7- Storage #");
            if (sepIndex <= 0) return;

            String landName = afterPrefix.substring(0, sepIndex);
            int index = Integer.parseInt(afterPrefix.substring(sepIndex + " §7- Storage #".length()).trim());

            LandData land = landManager.getLandByName(landName.toLowerCase(Locale.ROOT));
            if (land != null) {
                land.saveStorageInventory(index, event.getInventory());
                landManager.saveLands();
            }
        } catch (Exception ignored) {
        }
    }
          }
  
