package com.ayush.blazesmp.listener;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.manager.LandFlyManager;
import com.ayush.blazesmp.manager.LandManager;
import com.ayush.blazesmp.manager.RegionTitleManager;
import com.ayush.blazesmp.model.LandData;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Locale;

public class LandProtectionListener implements Listener {

    private final BLAZESMPS plugin;
    private final LandManager landManager;
    private final LandFlyManager flyManager;
    private final RegionTitleManager regionTitleManager;

    public LandProtectionListener(BLAZESMPS plugin, LandManager landManager,
                                  LandFlyManager flyManager, RegionTitleManager regionTitleManager) {
        this.plugin = plugin;
        this.landManager = landManager;
        this.flyManager = flyManager;
        this.regionTitleManager = regionTitleManager;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        regionTitleManager.updatePlayerZone(player, player.getLocation());
        flyManager.handleLocationCheck(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        flyManager.handleQuit(player);
        regionTitleManager.clearPlayer(player.getUniqueId());
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent event) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)
                || !plugin.getConfig().getBoolean("lands.protection-enabled", true)) return;
        LandData land = landManager.getLandAt(event.getBlock().getLocation());
        if (land != null && !land.hasAccess(event.getPlayer().getUniqueId()) && !event.getPlayer().isOp()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(plugin.msg("protected-break", "&cThis chunk is claimed by &e%land%&c.")
                    .replace("%land%", land.getName()));
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)
                || !plugin.getConfig().getBoolean("lands.protection-enabled", true)) return;
        LandData land = landManager.getLandAt(event.getBlock().getLocation());
        if (land != null && !land.hasAccess(event.getPlayer().getUniqueId()) && !event.getPlayer().isOp()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(plugin.msg("protected-place", "&cYou cannot place blocks inside claimed land &e%land%&c.")
                    .replace("%land%", land.getName()));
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
            event.getPlayer().sendMessage(plugin.msg("protected-interact", "&cYou must be trusted to interact in land &e%land%&c.")
                    .replace("%land%", land.getName()));
        }
    }

    @EventHandler
    public void onPvpDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;

        Player attacker = null;
        if (event.getDamager() instanceof Player p) {
            attacker = p;
        } else if (event.getDamager() instanceof Projectile proj && proj.getShooter() instanceof Player p) {
            attacker = p;
        }
        if (attacker == null || attacker.equals(victim)) return;

        LandData victimLand = landManager.getLandAt(victim.getLocation());
        LandData attackerLand = landManager.getLandAt(attacker.getLocation());

        if ((victimLand != null && !victimLand.isPvpEnabled())
                || (attackerLand != null && !attackerLand.isPvpEnabled())) {
            event.setCancelled(true);
            attacker.sendMessage(plugin.msg("pvp-disabled", "&cPvP is disabled in this land."));
        }
    }

    @EventHandler
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.CUSTOM) return;
        LandData land = landManager.getLandAt(event.getLocation());
        if (land == null) return;

        if (event.getEntityType() == EntityType.PHANTOM && !land.isPhantomsSpawnEnabled()) {
            event.setCancelled(true);
            return;
        }

        if (!land.isMobsSpawnEnabled()) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> {
            LandData land = landManager.getLandAt(block.getLocation());
            return land != null && !land.isExplosionDamageEnabled();
        });
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> {
            LandData land = landManager.getLandAt(block.getLocation());
            return land != null && !land.isExplosionDamageEnabled();
        });
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (event.getTo() == null) return;
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        Player player = event.getPlayer();
        regionTitleManager.updatePlayerZone(player, event.getTo());

        if (!plugin.getConfig().getBoolean("lands.enabled", true)) return;

        LandData toLand = landManager.getLandAt(event.getTo());
        if (toLand != null && toLand.getBanned().contains(player.getUniqueId()) && !player.isOp()) {
            Location safe = event.getFrom();
            player.teleport(safe);
            player.sendMessage(plugin.msg("land-banned-enter", "&cYou have been banned from the land %land%")
                    .replace("%land%", toLand.getName()));
            return;
        }

        flyManager.handleLocationCheck(player);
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
            
