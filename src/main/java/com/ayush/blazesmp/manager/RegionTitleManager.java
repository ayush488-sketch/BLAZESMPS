package com.ayush.blazesmp.manager;

import com.ayush.blazesmp.BLAZESMPS;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class RegionTitleManager {

    private final BLAZESMPS plugin;
    private final boolean worldGuardPresent;
    private final Map<UUID, String> lastZoneByPlayer = new ConcurrentHashMap<>();

    public RegionTitleManager(BLAZESMPS plugin) {
        this.plugin = plugin;
        this.worldGuardPresent = Bukkit.getPluginManager().getPlugin("WorldGuard") != null;
    }

    public void updatePlayerZone(Player player, Location loc) {
        if (!plugin.getConfig().getBoolean("regions.titles-enabled", true)) return;
        if (loc == null || loc.getWorld() == null) return;

        String regionName = getHighestPriorityWorldGuardRegion(loc);
        String currentZoneKey = regionName != null ? "RG:" + regionName.toLowerCase(Locale.ROOT) : "WILDERNESS";

        String previousZoneKey = lastZoneByPlayer.put(player.getUniqueId(), currentZoneKey);
        if (currentZoneKey.equals(previousZoneKey)) {
            return;
        }

        if (regionName != null) {
            String title = plugin.color(plugin.getConfig().getString("regions.safe-zone-title", "&6&l%region%"))
                    .replace("%region%", regionName.toUpperCase(Locale.ROOT));
            String subtitle = plugin.color(plugin.getConfig().getString("regions.safe-zone-subtitle", "&a&lYOU'RE IN THE SAFE ZONE"));
            player.sendTitle(title, subtitle, 10, 45, 10);
        } else {
            String title = plugin.color(plugin.getConfig().getString("regions.wilderness-title", "&a&lWILDERNESS"));
            String subtitle = plugin.color(plugin.getConfig().getString("regions.wilderness-subtitle", "&0&lFELL THE WILD &cYOU'RE IN DANGER ZONE"));
            player.sendTitle(title, subtitle, 10, 45, 10);
        }
    }

    public void clearPlayer(UUID uuid) {
        lastZoneByPlayer.remove(uuid);
    }

    private String getHighestPriorityWorldGuardRegion(Location loc) {
        if (!worldGuardPresent) return null;
        try {
            RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            RegionQuery query = container.createQuery();
            ApplicableRegionSet regions = query.getApplicableRegions(BukkitAdapter.adapt(loc));

            return regions.getRegions().stream()
                    .filter(r -> !r.getId().equalsIgnoreCase("__global__"))
                    .max(Comparator.comparingInt(ProtectedRegion::getPriority))
                    .map(ProtectedRegion::getId)
                    .orElse(null);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
