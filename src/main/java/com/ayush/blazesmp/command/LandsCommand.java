package com.ayush.blazesmp.command;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.manager.LandManager;
import com.ayush.blazesmp.model.LandData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class LandsCommand implements CommandExecutor, Listener {

    private final BLAZESMPS plugin;
    private final LandManager landManager;
    private final Map<UUID, String> pendingDelete = new HashMap<>();

    public LandsCommand(BLAZESMPS plugin, LandManager landManager) {
        this.plugin = plugin;
        this.landManager = landManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)) {
            sender.sendMessage("§cLands module is currently disabled.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("reload")) {
            if (!sender.hasPermission("blazesmp.reload")) {
                sender.sendMessage("§cYou do not have permission to reload BLAZESMPS.");
                return true;
            }
            plugin.reloadConfig();
            landManager.loadLands();
            sender.sendMessage("§aBLAZESMPS configuration and lands reloaded successfully.");
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("§cOnly players can execute this command.");
            return true;
        }

        switch (sub) {
            case "create" -> handleCreate(player, args);
            case "claim" -> handleClaim(player);
            case "unclaim" -> handleUnclaim(player);
            case "trust" -> handleTrust(player, args, true);
            case "untrust" -> handleTrust(player, args, false);
            case "ban" -> handleBan(player, args, true);
            case "unban" -> handleBan(player, args, false);
            case "setwarp" -> handleSetWarp(player, args);
            case "warp" -> handleWarp(player, args);
            case "storage" -> handleStorage(player, args);
            case "delete" -> handleDeletePrompt(player, args);
            default -> sendHelp(player);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6§l--- BLAZESMPS LANDS HELP ---");
        sender.sendMessage("§e/lands create <name> §7- Create a new land");
        sender.sendMessage("§e/lands claim §7- Claim the full chunk");
        sender.sendMessage("§e/lands unclaim §7- Unclaim the current chunk");
        sender.sendMessage("§e/lands trust <player> §7- Share land, bank, and storage access");
        sender.sendMessage("§e/lands untrust <player> §7- Remove trusted access");
        sender.sendMessage("§e/lands ban <player> §7- Ban player from land and remove them");
        sender.sendMessage("§e/lands unban <player> §7- Unban player from land");
        sender.sendMessage("§e/lands setwarp <name> §7- Set a land warp");
        sender.sendMessage("§e/lands warp <name> §7- Teleport to a land warp");
        sender.sendMessage("§e/lands storage [1/2/...] §7- Open double-chest land storage");
        sender.sendMessage("§e/lands delete <name> §7- Delete land via confirmation GUI");
        sender.sendMessage("§e/bank add <amount> | /bank take <amount>");
        sender.sendMessage("§e/cf add <amount> | /cf refund | /duel <player>");
    }

    private void handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands create <landname>");
            return;
        }
        String name = args[1];
        if (landManager.getLandByName(name) != null) {
            player.sendMessage("§cA land with that name already exists.");
            return;
        }
        landManager.createLand(name, player.getUniqueId());
        player.sendMessage("§aLand §e" + name + " §acreated! Use §e/lands claim §ato claim chunks.");
    }

    private void handleClaim(Player player) {
        List<String> disabledWorlds = plugin.getConfig().getStringList("lands.disabled-worlds");
        if (disabledWorlds.contains(player.getWorld().getName())) {
            player.sendMessage("§cLand claiming is disabled in this world.");
            return;
        }

        LandData existing = landManager.getLandAt(player.getLocation());
        if (existing != null) {
            player.sendMessage("§cThis chunk is already claimed by §e" + existing.getName() + "§c.");
            return;
        }

        List<LandData> owned = landManager.getLandsOwnedBy(player.getUniqueId());
        boolean requireLand = plugin.getConfig().getBoolean("lands.require-land-before-claim", true);

        if (owned.isEmpty()) {
            if (requireLand) {
                player.sendMessage("§cCreate a land first using §e/lands create <landname>§c.");
                return;
            }
            landManager.createLand(player.getName() + "_land", player.getUniqueId());
            owned = landManager.getLandsOwnedBy(player.getUniqueId());
        }

        int maxClaims = landManager.getMaxClaims(player);
        int currentClaims = landManager.getTotalClaimsForPlayer(player.getUniqueId());
        if (currentClaims >= maxClaims) {
            player.sendMessage("§cYou have reached your maximum chunk claim limit (§e" + maxClaims + "§c).");
            return;
        }

        LandData targetLand = owned.get(0);
        if (landManager.claimChunk(targetLand, player.getLocation())) {
            int cx = player.getLocation().getBlockX() >> 4;
            int cz = player.getLocation().getBlockZ() >> 4;
            player.sendMessage("§aClaimed full chunk (§e" + cx + ", " + cz + "§a) for land §e" + targetLand.getName() + "§a. (§7" + (currentClaims + 1) + "/" + maxClaims + "§a)");
        }
    }

    private void handleUnclaim(Player player) {
        LandData land = landManager.getLandAt(player.getLocation());
        if (land == null) {
            player.sendMessage("§cThis chunk is not claimed by any land.");
            return;
        }
        if (!land.getOwner().equals(player.getUniqueId())) {
            player.sendMessage("§cOnly the land owner can unclaim chunks.");
            return;
        }
        if (landManager.unclaimChunk(land, player.getLocation())) {
            player.sendMessage("§aChunk unclaimed successfully.");
        }
    }

    private void handleTrust(Player player, String[] args, boolean trust) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands " + (trust ? "trust" : "untrust") + " <playername>");
            return;
        }
        LandData land = getTargetLandForOwner(player);
        if (land == null) {
            player.sendMessage("§cYou do not own a land.");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("§cYou cannot target yourself with this command.");
            return;
        }

        if (trust) {
            land.getBanned().remove(target.getUniqueId());
            land.getTrusted().add(target.getUniqueId());
            landManager.saveLands();
            player.sendMessage("§aGranted §e" + args[1] + " §ashared access to your land, bank, and storage.");
        } else {
            land.getTrusted().remove(target.getUniqueId());
            landManager.saveLands();
            player.sendMessage("§eRemoved trusted access from §f" + args[1] + "§e.");
        }
    }

    private void handleBan(Player player, String[] args, boolean ban) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands " + (ban ? "ban" : "unban") + " <playername>");
            return;
        }
        LandData land = getTargetLandForOwner(player);
        if (land == null) {
            player.sendMessage("§cYou do not own a land.");
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage("§cYou cannot ban yourself from your land.");
            return;
        }

        if (ban) {
            land.getTrusted().remove(target.getUniqueId());
            land.getBanned().add(target.getUniqueId());
            landManager.saveLands();
            player.sendMessage("§cBanned §e" + args[1] + " §cfrom land §e" + land.getName() + "§c.");

            Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
            if (onlineTarget != null && landManager.getLandAt(onlineTarget.getLocation()) == land) {
                Location spawn = onlineTarget.getWorld().getSpawnLocation();
                onlineTarget.teleport(spawn);
                onlineTarget.sendMessage("§cYou have been banned from this land and removed from the claim.");
            }
        } else {
            land.getBanned().remove(target.getUniqueId());
            landManager.saveLands();
            player.sendMessage("§aUnbanned §e" + args[1] + " §afrom land §e" + land.getName() + "§a.");
        }
    }

    private void handleSetWarp(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands setwarp <warpname>");
            return;
        }
        LandData land = landManager.getLandAt(player.getLocation());
        if (land == null || !land.hasAccess(player.getUniqueId())) {
            player.sendMessage("§cYou must be standing in an accessible land to set a warp.");
            return;
        }
        String warpName = args[1].toLowerCase(Locale.ROOT);
        land.getWarps().put(warpName, player.getLocation().clone());
        landManager.saveLands();
        player.sendMessage("§aLand warp §e" + warpName + " §aset.");
    }

    private void handleWarp(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands warp <warpname>");
            return;
        }
        String warpName = args[1].toLowerCase(Locale.ROOT);
        for (LandData land : landManager.getAccessibleLands(player.getUniqueId())) {
            if (land.getBanned().contains(player.getUniqueId())) continue;
            Location dest = land.getWarps().get(warpName);
            if (dest != null && dest.getWorld() != null) {
                player.teleport(dest);
                player.sendMessage("§aTeleported to land warp §e" + warpName + "§a.");
                return;
            }
        }
        player.sendMessage("§cNo accessible land warp found with that name.");
    }

    private void handleStorage(Player player, String[] args) {
        boolean storageEnabled = plugin.getConfig().getBoolean("lands.storage-enabled", true);
        if (!storageEnabled) {
            player.sendMessage("§cLand storage is currently disabled.");
            return;
        }

        int storageIndex = 1;
        if (args.length >= 2) {
            try {
                storageIndex = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                player.sendMessage("§cInvalid storage number. Example: /lands storage 1");
                return;
            }
        }

        int maxStorages = landManager.getMaxStorages(player);
        if (storageIndex < 1 || storageIndex > maxStorages) {
            player.sendMessage("§cYou only have §e" + maxStorages + " §cstorage page(s) unlocked.");
            return;
        }

        LandData land = getTargetLandForAccess(player);
        if (land == null) {
            player.sendMessage("§cYou do not have access to any land.");
            return;
        }

        player.openInventory(land.getStorageInventory(storageIndex));
    }

    private void handleDeletePrompt(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands delete <landname>");
            return;
        }
        LandData land = landManager.getLandByName(args[1]);
        if (land == null) {
            player.sendMessage("§cLand not found.");
            return;
        }
        if (!land.getOwner().equals(player.getUniqueId()) && !player.isOp()) {
            player.sendMessage("§cOnly the land owner can delete this land.");
            return;
        }

        pendingDelete.put(player.getUniqueId(), land.getName());
        Inventory gui = Bukkit.createInventory(null, 27, "§8Delete Land: §c" + land.getName());

        ItemStack confirm = new ItemStack(Material.LIME_WOOL);
        ItemMeta cMeta = confirm.getItemMeta();
        if (cMeta != null) {
            cMeta.setDisplayName("§a§lCONFIRM DELETE");
            cMeta.setLore(List.of("§7Click to permanently delete this land."));
            confirm.setItemMeta(cMeta);
        }

        ItemStack cancel = new ItemStack(Material.RED_WOOL);
        ItemMeta xMeta = cancel.getItemMeta();
        if (xMeta != null) {
            xMeta.setDisplayName("§c§lCANCEL");
            xMeta.setLore(List.of("§7Click to cancel land deletion."));
            cancel.setItemMeta(xMeta);
        }

        gui.setItem(11, confirm);
        gui.setItem(15, cancel);
        player.openInventory(gui);
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        String title = event.getView().getTitle();
        if (!title.startsWith("§8Delete Land: §c")) return;

        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) return;

        String landName = pendingDelete.remove(player.getUniqueId());
        player.closeInventory();

        if (clicked.getType() == Material.LIME_WOOL && landName != null) {
            if (landManager.deleteLand(landName)) {
                player.sendMessage("§aLand §e" + landName + " §ahas been deleted.");
            }
        } else if (clicked.getType() == Material.RED_WOOL) {
            player.sendMessage("§eLand deletion cancelled.");
        }
    }

    private LandData getTargetLandForOwner(Player player) {
        LandData here = landManager.getLandAt(player.getLocation());
        if (here != null && here.getOwner().equals(player.getUniqueId())) return here;
        List<LandData> owned = landManager.getLandsOwnedBy(player.getUniqueId());
        return owned.isEmpty() ? null : owned.get(0);
    }

    private LandData getTargetLandForAccess(Player player) {
        LandData here = landManager.getLandAt(player.getLocation());
        if (here != null && here.hasAccess(player.getUniqueId())) return here;
        List<LandData> acc = landManager.getAccessibleLands(player.getUniqueId());
        return acc.isEmpty() ? null : acc.get(0);
    }
              }
            
