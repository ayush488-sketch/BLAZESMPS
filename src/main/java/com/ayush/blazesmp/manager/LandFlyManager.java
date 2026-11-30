package com.ayush.blazesmp.manager;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.model.LandData;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class LandFlyManager {

    private final BLAZESMPS plugin;
    private final LandManager landManager;

    private final Map<UUID, Boolean> flySessionActive = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> remainingSeconds = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> leaveCountdown = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> currentlyOutsideLand = new ConcurrentHashMap<>();
    private BukkitTask tickerTask;

    public LandFlyManager(BLAZESMPS plugin, LandManager landManager) {
        this.plugin = plugin;
        this.landManager = landManager;
        startTicker();
    }

    public void shutdown() {
        if (tickerTask != null) {
            tickerTask.cancel();
        }
        for (UUID uuid : flySessionActive.keySet()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.getGameMode() != GameMode.CREATIVE && p.getGameMode() != GameMode.SPECTATOR) {
                p.setFlying(false);
                p.setAllowFlight(false);
            }
        }
        flySessionActive.clear();
        remainingSeconds.clear();
        leaveCountdown.clear();
        currentlyOutsideLand.clear();
    }

    public void toggleLandFly(Player player) {
        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            player.sendMessage(plugin.msg("fly-already-creative", "&eYou already have flight in your current gamemode."));
            return;
        }

        UUID uuid = player.getUniqueId();
        if (flySessionActive.getOrDefault(uuid, false)) {
            disableFlyCompletely(player, true);
            return;
        }

        LandData here = landManager.getLandAt(player.getLocation());
        if (here == null || !here.hasAccess(uuid)) {
            player.sendMessage(plugin.msg("fly-outside-error", "&cYou can only enable land fly inside a land you own or are trusted in."));
            return;
        }

        int maxSeconds = landManager.getMaxFlySeconds(player);
        int secondsLeft = remainingSeconds.getOrDefault(uuid, maxSeconds);

        if (maxSeconds >= 0 && secondsLeft <= 0) {
            player.sendMessage(plugin.msg("fly-time-expired", "&cYour land fly time has expired."));
            return;
        }

        if (maxSeconds >= 0) {
            remainingSeconds.put(uuid, secondsLeft);
        } else {
            remainingSeconds.put(uuid, -1);
        }

        flySessionActive.put(uuid, true);
        currentlyOutsideLand.put(uuid, false);
        leaveCountdown.remove(uuid);

        player.setAllowFlight(true);
        player.setFlying(true);
        player.sendMessage(plugin.msg("fly-enabled", "&aFly enabled"));

        if (maxSeconds >= 0) {
            int mins = Math.max(1, secondsLeft / 60);
            player.sendMessage(plugin.msg("fly-time-remaining", "&7Land fly time remaining: &e%minutes% minute(s) &7(%seconds%s)")
                    .replace("%minutes%", String.valueOf(mins))
                    .replace("%seconds%", String.valueOf(secondsLeft)));
        }
    }

    public void handleLocationCheck(Player player) {
        if (!player.isOnline()) return;

        LandData here = landManager.getLandAt(player.getLocation());

        // Fullbright setting check
        if (here != null && here.isFullbrightEnabled()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 300, 0, true, false, false));
        } else {
            PotionEffect existing = player.getPotionEffect(PotionEffectType.NIGHT_VISION);
            if (existing != null && existing.isAmbient() && !existing.hasParticles()) {
                player.removePotionEffect(PotionEffectType.NIGHT_VISION);
            }
        }

        UUID uuid = player.getUniqueId();
        if (!flySessionActive.getOrDefault(uuid, false)) return;

        if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }

        boolean insideAllowedLand = (here != null && here.hasAccess(uuid));
        boolean wasOutside = currentlyOutsideLand.getOrDefault(uuid, false);

        if (insideAllowedLand) {
            if (wasOutside) {
                currentlyOutsideLand.put(uuid, false);
                leaveCountdown.remove(uuid);
                player.setAllowFlight(true);
                player.sendMessage(plugin.msg("fly-enabled", "&aFly enabled"));
            } else if (!player.getAllowFlight()) {
                player.setAllowFlight(true);
            }
        } else {
            if (!wasOutside) {
                currentlyOutsideLand.put(uuid, true);
                leaveCountdown.put(uuid, 5);
                player.sendMessage(plugin.msg("fly-disabling-countdown-start", "&cFly disabling in 5 seconds"));
            }
        }
    }

    public void handleQuit(Player player) {
        UUID uuid = player.getUniqueId();
        if (flySessionActive.remove(uuid) != null) {
            leaveCountdown.remove(uuid);
            currentlyOutsideLand.remove(uuid);
            if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
                player.setFlying(false);
                player.setAllowFlight(false);
            }
        }
    }

    private void disableFlyCompletely(Player player, boolean sendMessage) {
        UUID uuid = player.getUniqueId();
        flySessionActive.remove(uuid);
        leaveCountdown.remove(uuid);
        currentlyOutsideLand.remove(uuid);

        if (player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR) {
            player.setFlying(false);
            player.setAllowFlight(false);
        }
        if (sendMessage) {
            player.sendMessage(plugin.msg("fly-disabled", "&cFly disabled"));
        }
    }

    private void startTicker() {
        tickerTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (UUID uuid : flySessionActive.keySet()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player == null || !player.isOnline()) {
                    flySessionActive.remove(uuid);
                    leaveCountdown.remove(uuid);
                    currentlyOutsideLand.remove(uuid);
                    continue;
                }

                if (player.getGameMode() == GameMode.CREATIVE || player.getGameMode() == GameMode.SPECTATOR) {
                    continue;
                }

                handleLocationCheck(player);

                if (currentlyOutsideLand.getOrDefault(uuid, false)) {
                    int count = leaveCountdown.getOrDefault(uuid, 5);
                    if (count >= 1) {
                        player.sendMessage(plugin.msg("fly-countdown-number", "&c%seconds%")
                                .replace("%seconds%", String.valueOf(count)));
                        leaveCountdown.put(uuid, count - 1);
                    } else {
                        disableFlyCompletely(player, true);
                    }
                    continue;
                }

                int rem = remainingSeconds.getOrDefault(uuid, -1);
                if (rem >= 0) {
                    if (rem <= 0) {
                        player.sendMessage(plugin.msg("fly-time-expired", "&cYour land fly time has expired."));
                        disableFlyCompletely(player, true);
                    } else {
                        remainingSeconds.put(uuid, rem - 1);
                    }
                }
            }
        }, 20L, 20L);
    }
}
