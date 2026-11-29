package com.ayush.blazesmp.manager;

import com.ayush.blazesmp.BLAZESMPS;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class ModerationManager {

    private final BLAZESMPS plugin;
    private final File modFile;

    private final Map<UUID, Long> bannedPlayers = new HashMap<>();
    private final Map<UUID, String> banReasons = new HashMap<>();
    private final Map<UUID, Long> mutedPlayers = new HashMap<>();
    private final Map<UUID, String> muteReasons = new HashMap<>();

    private final Map<String, Long> bannedIps = new HashMap<>();
    private final Map<String, String> banIpReasons = new HashMap<>();
    private final Map<String, Long> mutedIps = new HashMap<>();
    private final Map<String, String> muteIpReasons = new HashMap<>();

    private final Map<UUID, List<String>> warnings = new HashMap<>();

    public ModerationManager(BLAZESMPS plugin) {
        this.plugin = plugin;
        this.modFile = new File(plugin.getDataFolder(), "moderation.yml");
        load();
    }

    public static long parseDurationMillis(String input) {
        if (input == null || input.isBlank()) return -1L;
        String lower = input.toLowerCase(Locale.ROOT).trim();
        if (lower.equals("perm") || lower.equals("permanent") || lower.equals("forever")) {
            return -1L;
        }
        try {
            char unit = lower.charAt(lower.length() - 1);
            long value = Long.parseLong(lower.substring(0, lower.length() - 1));
            if (value <= 0) return -1L;
            return switch (unit) {
                case 's' -> System.currentTimeMillis() + value * 1000L;
                case 'm' -> System.currentTimeMillis() + value * 60_000L;
                case 'h' -> System.currentTimeMillis() + value * 3_600_000L;
                case 'd' -> System.currentTimeMillis() + value * 86_400_000L;
                case 'w' -> System.currentTimeMillis() + value * 604_800_000L;
                default -> -1L;
            };
        } catch (Exception e) {
            return -1L;
        }
    }

    public static String formatDuration(long expiry) {
        if (expiry < 0) return "Permanent";
        long remainingMs = expiry - System.currentTimeMillis();
        if (remainingMs <= 0) return "Expired";
        long seconds = remainingMs / 1000L;
        long days = seconds / 86400;
        seconds %= 86400;
        long hours = seconds / 3600;
        seconds %= 3600;
        long minutes = seconds / 60;
        seconds %= 60;
        if (days > 0) return days + "d " + hours + "h";
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m " + seconds + "s";
        return seconds + "s";
    }

    public void banPlayer(UUID uuid, String reason, long expiry) {
        bannedPlayers.put(uuid, expiry);
        banReasons.put(uuid, reason);
        save();
    }

    public boolean isBanned(UUID uuid) {
        Long exp = bannedPlayers.get(uuid);
        if (exp == null) return false;
        if (exp >= 0 && System.currentTimeMillis() > exp) {
            bannedPlayers.remove(uuid);
            banReasons.remove(uuid);
            save();
            return false;
        }
        return true;
    }

    public String getBanReason(UUID uuid) {
        return banReasons.getOrDefault(uuid, "No reason specified");
    }

    public long getBanExpiry(UUID uuid) {
        return bannedPlayers.getOrDefault(uuid, -1L);
    }

    public void mutePlayer(UUID uuid, String reason, long expiry) {
        mutedPlayers.put(uuid, expiry);
        muteReasons.put(uuid, reason);
        save();
    }

    public boolean isMuted(UUID uuid) {
        Long exp = mutedPlayers.get(uuid);
        if (exp == null) return false;
        if (exp >= 0 && System.currentTimeMillis() > exp) {
            mutedPlayers.remove(uuid);
            muteReasons.remove(uuid);
            save();
            return false;
        }
        return true;
    }

    public String getMuteReason(UUID uuid) {
        return muteReasons.getOrDefault(uuid, "No reason specified");
    }

    public long getMuteExpiry(UUID uuid) {
        return mutedPlayers.getOrDefault(uuid, -1L);
    }

    public void banIp(String ip, String reason, long expiry) {
        bannedIps.put(ip, expiry);
        banIpReasons.put(ip, reason);
        save();
    }

    public boolean isIpBanned(String ip) {
        if (ip == null) return false;
        Long exp = bannedIps.get(ip);
        if (exp == null) return false;
        if (exp >= 0 && System.currentTimeMillis() > exp) {
            bannedIps.remove(ip);
            banIpReasons.remove(ip);
            save();
            return false;
        }
        return true;
    }

    public String getBanIpReason(String ip) {
        return banIpReasons.getOrDefault(ip, "IP banned");
    }

    public long getBanIpExpiry(String ip) {
        return bannedIps.getOrDefault(ip, -1L);
    }

    public void muteIp(String ip, String reason, long expiry) {
        mutedIps.put(ip, expiry);
        muteIpReasons.put(ip, reason);
        save();
    }

    public boolean isIpMuted(String ip) {
        if (ip == null) return false;
        Long exp = mutedIps.get(ip);
        if (exp == null) return false;
        if (exp >= 0 && System.currentTimeMillis() > exp) {
            mutedIps.remove(ip);
            muteIpReasons.remove(ip);
            save();
            return false;
        }
        return true;
    }

    public String getMuteIpReason(String ip) {
        return muteIpReasons.getOrDefault(ip, "IP muted");
    }

    public long getMuteIpExpiry(String ip) {
        return mutedIps.getOrDefault(ip, -1L);
    }

    public int addWarning(UUID uuid, String reason) {
        List<String> list = warnings.computeIfAbsent(uuid, k -> new ArrayList<>());
        list.add(reason);
        save();
        return list.size();
    }

    public int getWarningCount(UUID uuid) {
        List<String> list = warnings.get(uuid);
        return list == null ? 0 : list.size();
    }

    public void save() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Long> e : bannedPlayers.entrySet()) {
            String p = "bans.players." + e.getKey();
            yaml.set(p + ".expiry", e.getValue());
            yaml.set(p + ".reason", banReasons.getOrDefault(e.getKey(), ""));
        }
        for (Map.Entry<UUID, Long> e : mutedPlayers.entrySet()) {
            String p = "mutes.players." + e.getKey();
            yaml.set(p + ".expiry", e.getValue());
            yaml.set(p + ".reason", muteReasons.getOrDefault(e.getKey(), ""));
        }
        for (Map.Entry<String, Long> e : bannedIps.entrySet()) {
            String safeKey = e.getKey().replace('.', '_');
            String p = "bans.ips." + safeKey;
            yaml.set(p + ".ip", e.getKey());
            yaml.set(p + ".expiry", e.getValue());
            yaml.set(p + ".reason", banIpReasons.getOrDefault(e.getKey(), ""));
        }
        for (Map.Entry<String, Long> e : mutedIps.entrySet()) {
            String safeKey = e.getKey().replace('.', '_');
            String p = "mutes.ips." + safeKey;
            yaml.set(p + ".ip", e.getKey());
            yaml.set(p + ".expiry", e.getValue());
            yaml.set(p + ".reason", muteIpReasons.getOrDefault(e.getKey(), ""));
        }
        for (Map.Entry<UUID, List<String>> e : warnings.entrySet()) {
            yaml.set("warns." + e.getKey(), e.getValue());
        }
        try {
            yaml.save(modFile);
        } catch (IOException ex) {
            plugin.getLogger().severe("Failed to save moderation.yml: " + ex.getMessage());
        }
    }

    public void load() {
        bannedPlayers.clear();
        banReasons.clear();
        mutedPlayers.clear();
        muteReasons.clear();
        bannedIps.clear();
        banIpReasons.clear();
        mutedIps.clear();
        muteIpReasons.clear();
        warnings.clear();

        if (!modFile.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(modFile);

        ConfigurationSection bp = yaml.getConfigurationSection("bans.players");
        if (bp != null) {
            for (String k : bp.getKeys(false)) {
                UUID u = UUID.fromString(k);
                bannedPlayers.put(u, bp.getLong(k + ".expiry", -1L));
                banReasons.put(u, bp.getString(k + ".reason", ""));
            }
        }
        ConfigurationSection mp = yaml.getConfigurationSection("mutes.players");
        if (mp != null) {
            for (String k : mp.getKeys(false)) {
                UUID u = UUID.fromString(k);
                mutedPlayers.put(u, mp.getLong(k + ".expiry", -1L));
                muteReasons.put(u, mp.getString(k + ".reason", ""));
            }
        }
        ConfigurationSection bi = yaml.getConfigurationSection("bans.ips");
        if (bi != null) {
            for (String k : bi.getKeys(false)) {
                String ip = bi.getString(k + ".ip", k.replace('_', '.'));
                bannedIps.put(ip, bi.getLong(k + ".expiry", -1L));
                banIpReasons.put(ip, bi.getString(k + ".reason", ""));
            }
        }
        ConfigurationSection mi = yaml.getConfigurationSection("mutes.ips");
        if (mi != null) {
            for (String k : mi.getKeys(false)) {
                String ip = mi.getString(k + ".ip", k.replace('_', '.'));
                mutedIps.put(ip, mi.getLong(k + ".expiry", -1L));
                muteIpReasons.put(ip, mi.getString(k + ".reason", ""));
            }
        }
        ConfigurationSection ws = yaml.getConfigurationSection("warns");
        if (ws != null) {
            for (String k : ws.getKeys(false)) {
                warnings.put(UUID.fromString(k), new ArrayList<>(ws.getStringList(k)));
            }
        }
    }
                                                        }
                  
