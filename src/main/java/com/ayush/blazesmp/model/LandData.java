package com.ayush.blazesmp.model;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class LandData {

    private final String name;
    private UUID owner;
    private final Set<UUID> trusted = new HashSet<>();
    private final Set<UUID> banned = new HashSet<>();
    private final Set<String> claimedChunks = new HashSet<>();
    private final Map<String, Location> warps = new HashMap<>();
    private double bankBalance = 0.0;
    private final Map<Integer, List<ItemStack>> storageContents = new HashMap<>();

    private boolean pvpEnabled = false;
    private boolean mobsSpawnEnabled = true;
    private boolean fullbrightEnabled = false;
    private boolean phantomsSpawnEnabled = true;
    private boolean explosionDamageEnabled = false;

    public LandData(String name, UUID owner) {
        this.name = name;
        this.owner = owner;
    }

    public String getName() {
        return name;
    }

    public UUID getOwner() {
        return owner;
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    public Set<UUID> getTrusted() {
        return trusted;
    }

    public Set<UUID> getBanned() {
        return banned;
    }

    public Set<String> getClaimedChunks() {
        return claimedChunks;
    }

    public Map<String, Location> getWarps() {
        return warps;
    }

    public double getBankBalance() {
        return bankBalance;
    }

    public void setBankBalance(double bankBalance) {
        this.bankBalance = Math.max(0.0, bankBalance);
    }

    public Map<Integer, List<ItemStack>> getStorageContents() {
        return storageContents;
    }

    public boolean isPvpEnabled() {
        return pvpEnabled;
    }

    public void setPvpEnabled(boolean pvpEnabled) {
        this.pvpEnabled = pvpEnabled;
    }

    public boolean isMobsSpawnEnabled() {
        return mobsSpawnEnabled;
    }

    public void setMobsSpawnEnabled(boolean mobsSpawnEnabled) {
        this.mobsSpawnEnabled = mobsSpawnEnabled;
    }

    public boolean isFullbrightEnabled() {
        return fullbrightEnabled;
    }

    public void setFullbrightEnabled(boolean fullbrightEnabled) {
        this.fullbrightEnabled = fullbrightEnabled;
    }

    public boolean isPhantomsSpawnEnabled() {
        return phantomsSpawnEnabled;
    }

    public void setPhantomsSpawnEnabled(boolean phantomsSpawnEnabled) {
        this.phantomsSpawnEnabled = phantomsSpawnEnabled;
    }

    public boolean isExplosionDamageEnabled() {
        return explosionDamageEnabled;
    }

    public void setExplosionDamageEnabled(boolean explosionDamageEnabled) {
        this.explosionDamageEnabled = explosionDamageEnabled;
    }

    public boolean hasAccess(UUID playerId) {
        return playerId.equals(owner) || trusted.contains(playerId);
    }

    public Set<UUID> getAllMembers() {
        Set<UUID> all = new HashSet<>(trusted);
        all.add(owner);
        return all;
    }

    public Inventory getStorageInventory(int index) {
        Inventory inv = Bukkit.createInventory(null, 54, "§8" + name + " §7- Storage #" + index);
        List<ItemStack> items = storageContents.get(index);
        if (items != null) {
            for (int i = 0; i < Math.min(items.size(), 54); i++) {
                if (items.get(i) != null) {
                    inv.setItem(i, items.get(i).clone());
                }
            }
        }
        return inv;
    }

    public void saveStorageInventory(int index, Inventory inv) {
        List<ItemStack> list = new ArrayList<>(54);
        for (int i = 0; i < 54; i++) {
            ItemStack item = inv.getItem(i);
            list.add(item != null ? item.clone() : null);
        }
        storageContents.put(index, list);
    }

    public static String chunkKey(World world, int chunkX, int chunkZ) {
        return world.getName() + ":" + chunkX + ":" + chunkZ;
    }
    }
