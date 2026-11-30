package com.ayush.blazesmp.manager;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.model.LandData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachmentInfo;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class LandManager {

    private final BLAZESMPS plugin;
    private final Map<String, LandData> landsByName = new LinkedHashMap<>();
    private final Map<String, LandData> chunkToLand = new HashMap<>();
    private final File landsFile;

    public LandManager(BLAZESMPS plugin) {
        this.plugin = plugin;
        this.landsFile = new File(plugin.getDataFolder(), "lands.yml");
        loadLands();
    }

    public int getMaxClaims(Player player) {
        int max = plugin.getConfig().getInt("settings.default-max-claims", 20);
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String perm = info.getPermission().toLowerCase(Locale.ROOT);
            if (perm.startsWith("blazesmp.claims.")) {
                try {
                    int val = Integer.parseInt(perm.substring("blazesmp.claims.".length()));
                    if (val > max) max = val;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return max;
    }

    public int getMaxStorages(Player player) {
        int max = plugin.getConfig().getInt("settings.default-max-storages", 1);
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String perm = info.getPermission().toLowerCase(Locale.ROOT);
            if (perm.startsWith("blazesmp.storage.")) {
                try {
                    int val = Integer.parseInt(perm.substring("blazesmp.storage.".length()));
                    if (val > max) max = val;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return max;
    }

    public int getMaxFlySeconds(Player player) {
        int defaultMinutes = plugin.getConfig().getInt("settings.default-fly-minutes", 10);
        int bestMinutes = defaultMinutes;
        boolean foundCustom = false;

        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) continue;
            String perm = info.getPermission().toLowerCase(Locale.ROOT);
            if (perm.equals("blazesmp.fly.unlimited") || perm.equals("blazesmp.fly.*")) {
                return -1;
            }
            if (perm.startsWith("blazesmp.fly.")) {
                try {
                    int mins = Integer.parseInt(perm.substring("blazesmp.fly.".length()));
                    if (!foundCustom || mins > bestMinutes) {
                        bestMinutes = mins;
                        foundCustom = true;
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return bestMinutes < 0 ? -1 : bestMinutes * 60;
    }

    public LandData createLand(String name, UUID owner) {
        String key = name.toLowerCase(Locale.ROOT);
        if (landsByName.containsKey(key)) return null;
        LandData land = new LandData(name, owner);
        landsByName.put(key, land);
        saveLands();
        return land;
    }

    public boolean deleteLand(String name) {
        LandData removed = landsByName.remove(name.toLowerCase(Locale.ROOT));
        if (removed == null) return false;
        chunkToLand.entrySet().removeIf(entry -> entry.getValue().getName().equalsIgnoreCase(removed.getName()));
        saveLands();
        return true;
    }

    public LandData getLandByName(String name) {
        return landsByName.get(name.toLowerCase(Locale.ROOT));
    }

    public LandData getLandAt(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        String key = LandData.chunkKey(loc.getWorld(), loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
        return chunkToLand.get(key);
    }

    public boolean claimChunk(LandData land, Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        String key = LandData.chunkKey(loc.getWorld(), loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
        if (chunkToLand.containsKey(key)) return false;
        land.getClaimedChunks().add(key);
        chunkToLand.put(key, land);
        saveLands();
        return true;
    }

    public boolean unclaimChunk(LandData land, Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        String key = LandData.chunkKey(loc.getWorld(), loc.getBlockX() >> 4, loc.getBlockZ() >> 4);
        if (!land.getClaimedChunks().remove(key)) return false;
        chunkToLand.remove(key);
        saveLands();
        return true;
    }

    public List<LandData> getLandsOwnedBy(UUID uuid) {
        List<LandData> result = new ArrayList<>();
        for (LandData land : landsByName.values()) {
            if (land.getOwner().equals(uuid)) {
                result.add(land);
            }
        }
        return result;
    }

    public List<LandData> getAccessibleLands(UUID uuid) {
        List<LandData> result = new ArrayList<>();
        for (LandData land : landsByName.values()) {
            if (land.hasAccess(uuid)) {
                result.add(land);
            }
        }
        return result;
    }

    public int getTotalClaimsForPlayer(UUID uuid) {
        int total = 0;
        for (LandData land : getLandsOwnedBy(uuid)) {
            total += land.getClaimedChunks().size();
        }
        return total;
    }

    public double getTotalBankForPlayer(UUID uuid) {
        double total = 0.0;
        for (LandData land : getLandsOwnedBy(uuid)) {
            total += land.getBankBalance();
        }
        return total;
    }

    public void saveLands() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (LandData land : landsByName.values()) {
            String path = "lands." + land.getName().toLowerCase(Locale.ROOT);
            yaml.set(path + ".name", land.getName());
            yaml.set(path + ".owner", land.getOwner().toString());
            yaml.set(path + ".bank", land.getBankBalance());
            yaml.set(path + ".trusted", land.getTrusted().stream().map(UUID::toString).toList());
            yaml.set(path + ".banned", land.getBanned().stream().map(UUID::toString).toList());
            yaml.set(path + ".chunks", new ArrayList<>(land.getClaimedChunks()));

            yaml.set(path + ".settings.pvp", land.isPvpEnabled());
            yaml.set(path + ".settings.mobs-spawn", land.isMobsSpawnEnabled());
            yaml.set(path + ".settings.fullbright", land.isFullbrightEnabled());
            yaml.set(path + ".settings.phantoms-spawn", land.isPhantomsSpawnEnabled());
            yaml.set(path + ".settings.explosion-damage", land.isExplosionDamageEnabled());

            for (Map.Entry<String, Location> w : land.getWarps().entrySet()) {
                Location l = w.getValue();
                if (l.getWorld() != null) {
                    String wp = path + ".warps." + w.getKey();
                    yaml.set(wp + ".world", l.getWorld().getName());
                    yaml.set(wp + ".x", l.getX());
                    yaml.set(wp + ".y", l.getY());
                    yaml.set(wp + ".z", l.getZ());
                    yaml.set(wp + ".yaw", l.getYaw());
                    yaml.set(wp + ".pitch", l.getPitch());
                }
            }

            for (Map.Entry<Integer, List<ItemStack>> st : land.getStorageContents().entrySet()) {
                yaml.set(path + ".storages." + st.getKey(), st.getValue());
            }
        }
        try {
            yaml.save(landsFile);
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to save lands.yml: " + e.getMessage());
        }
    }

    public void loadLands() {
        landsByName.clear();
        chunkToLand.clear();
        if (!landsFile.exists()) return;

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(landsFile);
        ConfigurationSection landsSec = yaml.getConfigurationSection("lands");
        if (landsSec == null) return;

        for (String key : landsSec.getKeys(false)) {
            ConfigurationSection sec = landsSec.getConfigurationSection(key);
            if (sec == null) continue;

            String name = sec.getString("name", key);
            UUID owner = UUID.fromString(Objects.requireNonNull(sec.getString("owner")));
            LandData land = new LandData(name, owner);
            land.setBankBalance(sec.getDouble("bank", 0.0));

            land.setPvpEnabled(sec.getBoolean("settings.pvp", false));
            land.setMobsSpawnEnabled(sec.getBoolean("settings.mobs-spawn", true));
            land.setFullbrightEnabled(sec.getBoolean("settings.fullbright", false));
            land.setPhantomsSpawnEnabled(sec.getBoolean("settings.phantoms-spawn", true));
            land.setExplosionDamageEnabled(sec.getBoolean("settings.explosion-damage", false));

            for (String s : sec.getStringList("trusted")) {
                land.getTrusted().add(UUID.fromString(s));
            }
            for (String s : sec.getStringList("banned")) {
                land.getBanned().add(UUID.fromString(s));
            }
            for (String chunk : sec.getStringList("chunks")) {
                land.getClaimedChunks().add(chunk);
                chunkToLand.put(chunk, land);
            }

            ConfigurationSection warpsSec = sec.getConfigurationSection("warps");
            if (warpsSec != null) {
                for (String wName : warpsSec.getKeys(false)) {
                    ConfigurationSection ws = warpsSec.getConfigurationSection(wName);
                    if (ws == null) continue;
                    World world = Bukkit.getWorld(Objects.requireNonNullElse(ws.getString("world"), ""));
                    if (world != null) {
                        land.getWarps().put(wName.toLowerCase(Locale.ROOT), new Location(
                                world, ws.getDouble("x"), ws.getDouble("y"), ws.getDouble("z"),
                                (float) ws.getDouble("yaw"), (float) ws.getDouble("pitch")
                        ));
                    }
                }
            }

            ConfigurationSection storSec = sec.getConfigurationSection("storages");
            if (storSec != null) {
                for (String idxStr : storSec.getKeys(false)) {
                    int idx = Integer.parseInt(idxStr);
                    List<?> raw = storSec.getList(idxStr);
                    if (raw != null) {
                        List<ItemStack> list = new ArrayList<>();
                        for (Object o : raw) {
                            list.add(o instanceof ItemStack item ? item : null);
                        }
                        land.getStorageContents().put(idx, list);
                    }
                }
            }

            landsByName.put(name.toLowerCase(Locale.ROOT), land);
        }
    }
             }
                
