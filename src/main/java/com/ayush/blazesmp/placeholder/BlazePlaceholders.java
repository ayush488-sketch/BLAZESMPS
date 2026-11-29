package com.ayush.blazesmp.placeholder;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.manager.LandManager;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class BlazePlaceholders extends PlaceholderExpansion {

    private final BLAZESMPS plugin;
    private final LandManager landManager;

    public BlazePlaceholders(BLAZESMPS plugin, LandManager landManager) {
        this.plugin = plugin;
        this.landManager = landManager;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "blazesmp";
    }

    @Override
    public @NotNull String getAuthor() {
        return "Ayush";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onRequest(OfflinePlayer player, @NotNull String params) {
        if (player == null) return "0";
        String key = params.toLowerCase(Locale.ROOT);

        return switch (key) {
            case "claims" -> String.valueOf(landManager.getTotalClaimsForPlayer(player.getUniqueId()));
            case "bank" -> String.valueOf(landManager.getTotalBankForPlayer(player.getUniqueId()));
            case "max_claims" -> player.isOnline()
                    ? String.valueOf(landManager.getMaxClaims((Player) player))
                    : String.valueOf(plugin.getConfig().getInt("settings.default-max-claims", 20));
            case "storages" -> player.isOnline()
                    ? String.valueOf(landManager.getMaxStorages((Player) player))
                    : String.valueOf(plugin.getConfig().getInt("settings.default-max-storages", 1));
            default -> null;
        };
    }
              }
              
