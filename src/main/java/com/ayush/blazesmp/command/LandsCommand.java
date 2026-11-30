package com.ayush.blazesmp.command;

import com.ayush.blazesmp.BLAZESMPS;
import com.ayush.blazesmp.manager.LandFlyManager;
import com.ayush.blazesmp.manager.LandManager;
import com.ayush.blazesmp.model.LandData;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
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
import java.util.concurrent.ConcurrentHashMap;

public class LandsCommand implements CommandExecutor, Listener {

    private static final class TrustInvite {
        final UUID ownerId;
        final String landName;

        TrustInvite(UUID ownerId, String landName) {
            this.ownerId = ownerId;
            this.landName = landName;
        }
    }

    private final BLAZESMPS plugin;
    private final LandManager landManager;
    private final LandFlyManager flyManager;

    private final Map<UUID, String> pendingDelete = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> pendingTrustConfirm = new ConcurrentHashMap<>();
    private final Map<UUID, TrustInvite> pendingTrustInvites = new ConcurrentHashMap<>();

    public LandsCommand(BLAZESMPS plugin, LandManager landManager, LandFlyManager flyManager) {
        this.plugin = plugin;
        this.landManager = landManager;
        this.flyManager = flyManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!plugin.getConfig().getBoolean("lands.enabled", true)) {
            sender.sendMessage(plugin.msg("lands-disabled", "&cLands module is currently disabled."));
            return true;
        }

        String cmdName = command.getName().toLowerCase(Locale.ROOT);
        if (cmdName.equals("settings")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(plugin.msg("only-players", "&cOnly players can execute this command."));
                return true;
            }
            openSettingsGui(player);
            return true;
        }

        if (cmdName.equals("fly")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(plugin.msg("only-players", "&cOnly players can execute this command."));
                return true;
            }
            flyManager.toggleLandFly(player);
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);

        if (sub.equals("reload")) {
            if (!sender.hasPermission("blazesmp.reload")) {
                sender.sendMessage(plugin.msg("no-permission", "&cYou do not have permission to do that."));
                return true;
            }
            plugin.reloadConfig();
            landManager.loadLands();
            sender.sendMessage(plugin.msg("reload-success", "&aBLAZESMPS configuration and lands reloaded successfully."));
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.msg("only-players", "&cOnly players can execute this command."));
            return true;
        }

        switch (sub) {
            case "create" -> handleCreate(player, args);
            case "claim" -> handleClaim(player);
            case "unclaim" -> handleUnclaim(player);
            case "trust" -> handleTrustRequest(player, args);
            case "trustconfirm" -> handleTrustConfirm(player, args);
            case "trustinvite" -> handleTrustInviteResponse(player, args);
            case "untrust" -> handleUntrust(player, args);
            case "ban" -> handleBan(player, args, true);
            case "unban" -> handleBan(player, args, false);
            case "setwarp" -> handleSetWarp(player, args);
            case "warp" -> handleWarp(player, args);
            case "storage" -> handleStorage(player, args);
            case "settings" -> openSettingsGui(player);
            case "fly" -> flyManager.toggleLandFly(player);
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
        sender.sendMessage("§e/lands trust <player> §7- Send a trust invite to a player");
        sender.sendMessage("§e/lands untrust <player> §7- Remove trusted access");
        sender.sendMessage("§e/lands ban <player> §7- Ban player from land");
        sender.sendMessage("§e/lands unban <player> §7- Unban player from land");
        sender.sendMessage("§e/lands settings §7or §e/settings §7- Open land settings GUI");
        sender.sendMessage("§e/land fly §7or §e/fly §7- Toggle flight inside your land");
        sender.sendMessage("§e/lands setwarp <name> | /lands warp <name>");
        sender.sendMessage("§e/lands storage [1/2/...] | /lands delete <name>");
        sender.sendMessage("§e/bank add <amount> | /bank take <amount>");
    }

    private void handleCreate(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands create <landname>");
            return;
        }
        String name = args[1];
        if (landManager.getLandByName(name) != null) {
            player.sendMessage(plugin.msg("land-exists", "&cA land with that name already exists."));
            return;
        }
        landManager.createLand(name, player.getUniqueId());
        player.sendMessage(plugin.msg("land-created", "&aLand &e%land% &acreated! Use &e/lands claim &ato claim chunks.")
                .replace("%land%", name));
    }

    private void handleClaim(Player player) {
        List<String> disabledWorlds = plugin.getConfig().getStringList("lands.disabled-worlds");
        if (disabledWorlds.contains(player.getWorld().getName())) {
            player.sendMessage(plugin.msg("world-disabled", "&cLand claiming is disabled in this world."));
            return;
        }

        LandData existing = landManager.getLandAt(player.getLocation());
        if (existing != null) {
            player.sendMessage(plugin.msg("already-claimed", "&cThis chunk is already claimed by &e%land%&c.")
                    .replace("%land%", existing.getName()));
            return;
        }

        List<LandData> owned = landManager.getLandsOwnedBy(player.getUniqueId());
        boolean requireLand = plugin.getConfig().getBoolean("lands.require-land-before-claim", true);

        if (owned.isEmpty()) {
            if (requireLand) {
                player.sendMessage(plugin.msg("require-land-first", "&cCreate a land first using &e/lands create <landname>&c."));
                return;
            }
            landManager.createLand(player.getName() + "_land", player.getUniqueId());
            owned = landManager.getLandsOwnedBy(player.getUniqueId());
        }

        int maxClaims = landManager.getMaxClaims(player);
        int currentClaims = landManager.getTotalClaimsForPlayer(player.getUniqueId());
        if (currentClaims >= maxClaims) {
            player.sendMessage(plugin.msg("out-of-claims", "&cYou don't have any more claims left"));
            return;
        }

        LandData targetLand = owned.get(0);
        if (landManager.claimChunk(targetLand, player.getLocation())) {
            int cx = player.getLocation().getBlockX() >> 4;
            int cz = player.getLocation().getBlockZ() >> 4;
            player.sendMessage(plugin.msg("chunk-claimed", "&aClaimed full chunk (&e%x%, %z%&a) for land &e%land%&a. (&7%current%/%max%&a)")
                    .replace("%x%", String.valueOf(cx))
                    .replace("%z%", String.valueOf(cz))
                    .replace("%land%", targetLand.getName())
                    .replace("%current%", String.valueOf(currentClaims + 1))
                    .replace("%max%", String.valueOf(maxClaims)));
        }
    }

    private void handleUnclaim(Player player) {
        LandData land = landManager.getLandAt(player.getLocation());
        if (land == null) {
            player.sendMessage(plugin.msg("not-claimed", "&cThis chunk is not claimed by any land."));
            return;
        }
        if (!land.getOwner().equals(player.getUniqueId())) {
            player.sendMessage(plugin.msg("not-owner", "&cOnly the land owner can do this."));
            return;
        }
        if (landManager.unclaimChunk(land, player.getLocation())) {
            player.sendMessage(plugin.msg("chunk-unclaimed", "&aChunk unclaimed successfully."));
        }
    }

    private void handleTrustRequest(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands trust <playername>");
            return;
        }
        LandData land = getTargetLandForOwner(player);
        if (land == null) {
            player.sendMessage(plugin.msg("no-land-owned", "&cYou do not own a land."));
            return;
        }

        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null || !target.isOnline()) {
            player.sendMessage(plugin.msg("player-not-online", "&cPlayer '%player%' must be online to receive a trust invite.")
                    .replace("%player%", args[1]));
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(plugin.msg("cannot-target-self", "&cYou cannot target yourself."));
            return;
        }
        if (land.getTrusted().contains(target.getUniqueId())) {
            player.sendMessage(plugin.msg("already-trusted", "&e%player% is already trusted in your land.")
                    .replace("%player%", target.getName()));
            return;
        }

        pendingTrustConfirm.put(player.getUniqueId(), target.getUniqueId());

        player.sendMessage(plugin.msg("trust-confirm-prompt", "&eAre you sure and want to trust the player &b%player%")
                .replace("%player%", target.getName()));
        TextComponent yesBtn = new TextComponent("§a§l[Yes] ");
        yesBtn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lands trustconfirm yes"));

        TextComponent noBtn = new TextComponent("§c§l[No]");
        noBtn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lands trustconfirm no"));

        player.spigot().sendMessage(yesBtn, noBtn);
    }

    private void handleTrustConfirm(Player owner, String[] args) {
        UUID targetId = pendingTrustConfirm.remove(owner.getUniqueId());
        if (targetId == null) {
            owner.sendMessage(plugin.msg("no-pending-confirm", "&cYou have no pending trust confirmation."));
            return;
        }

        String choice = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "no";
        if (!choice.equals("yes")) {
            owner.sendMessage(plugin.msg("trust-confirm-cancelled", "&cTrust request cancelled."));
            return;
        }

        LandData land = getTargetLandForOwner(owner);
        if (land == null) {
            owner.sendMessage(plugin.msg("no-land-owned", "&cYou do not own a land."));
            return;
        }

        Player target = Bukkit.getPlayer(targetId);
        if (target == null || !target.isOnline()) {
            owner.sendMessage(plugin.msg("player-not-online", "&cPlayer '%player%' must be online to receive a trust invite.")
                    .replace("%player%", "Player"));
            return;
        }

        pendingTrustInvites.put(target.getUniqueId(), new TrustInvite(owner.getUniqueId(), land.getName()));
        owner.sendMessage(plugin.msg("trust-invite-sent", "&aTrust invitation sent to &e%player%&a.")
                .replace("%player%", target.getName()));

        target.sendMessage(plugin.msg("trust-invite-received", "&e%owner% wants to trust you in the land &6%land%")
                .replace("%owner%", owner.getName())
                .replace("%land%", land.getName()));
        TextComponent acceptBtn = new TextComponent("§a§l[Accept] ");
        acceptBtn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lands trustinvite accept"));

        TextComponent declineBtn = new TextComponent("§c§l[Decline]");
        declineBtn.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/lands trustinvite decline"));

        target.spigot().sendMessage(acceptBtn, declineBtn);
    }

    private void handleTrustInviteResponse(Player target, String[] args) {
        TrustInvite invite = pendingTrustInvites.remove(target.getUniqueId());
        if (invite == null) {
            target.sendMessage(plugin.msg("no-pending-invite", "&cYou do not have any pending land trust invite."));
            return;
        }

        String choice = args.length >= 2 ? args[1].toLowerCase(Locale.ROOT) : "decline";
        Player owner = Bukkit.getPlayer(invite.ownerId);

        if (!choice.equals("accept")) {
            target.sendMessage(plugin.msg("trust-invite-declined-target", "&cYou declined the trust invite for land &e%land%&c.")
                    .replace("%land%", invite.landName));
            if (owner != null && owner.isOnline()) {
                owner.sendMessage(plugin.msg("trust-invite-declined-owner", "&c%player% declined your land trust invitation.")
                        .replace("%player%", target.getName()));
            }
            return;
        }

        LandData land = landManager.getLandByName(invite.landName);
        if (land == null) {
            target.sendMessage(plugin.msg("land-not-found", "&cLand not found."));
            return;
        }

        land.getBanned().remove(target.getUniqueId());
        land.getTrusted().add(target.getUniqueId());
        landManager.saveLands();

        String broadcastMsg = plugin.msg("trust-member-joined", "&a%player% is now a member of the land %land%")
                .replace("%player%", target.getName())
                .replace("%land%", land.getName());
        for (UUID memberId : land.getAllMembers()) {
            Player member = Bukkit.getPlayer(memberId);
            if (member != null && member.isOnline()) {
                member.sendMessage(broadcastMsg);
            }
        }
    }

    private void handleUntrust(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands untrust <playername>");
            return;
        }
        LandData land = getTargetLandForOwner(player);
        if (land == null) {
            player.sendMessage(plugin.msg("no-land-owned", "&cYou do not own a land."));
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(plugin.msg("cannot-target-self", "&cYou cannot target yourself."));
            return;
        }

        land.getTrusted().remove(target.getUniqueId());
        landManager.saveLands();
        player.sendMessage(plugin.msg("untrust-success", "&eRemoved trusted access from &f%player%&e.")
                .replace("%player%", args[1]));
    }

    private void handleBan(Player player, String[] args, boolean ban) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands " + (ban ? "ban" : "unban") + " <playername>");
            return;
        }
        LandData land = getTargetLandForOwner(player);
        if (land == null) {
            player.sendMessage(plugin.msg("no-land-owned", "&cYou do not own a land."));
            return;
        }

        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (target.getUniqueId().equals(player.getUniqueId())) {
            player.sendMessage(plugin.msg("cannot-target-self", "&cYou cannot target yourself."));
            return;
        }

        if (ban) {
            land.getTrusted().remove(target.getUniqueId());
            land.getBanned().add(target.getUniqueId());
            landManager.saveLands();
            player.sendMessage(plugin.msg("land-ban-success", "&cBanned &e%player% &cfrom land &e%land%&c.")
                    .replace("%player%", args[1])
                    .replace("%land%", land.getName()));

            Player onlineTarget = Bukkit.getPlayer(target.getUniqueId());
            if (onlineTarget != null && landManager.getLandAt(onlineTarget.getLocation()) == land) {
                Location spawn = onlineTarget.getWorld().getSpawnLocation();
                onlineTarget.teleport(spawn);
                onlineTarget.sendMessage(plugin.msg("land-banned-kicked", "&cYou have been banned from the land %land%")
                        .replace("%land%", land.getName()));
            }
        } else {
            land.getBanned().remove(target.getUniqueId());
            landManager.saveLands();
            player.sendMessage(plugin.msg("land-unban-success", "&aUnbanned &e%player% &afrom land &e%land%&a.")
                    .replace("%player%", args[1])
                    .replace("%land%", land.getName()));
        }
    }

    private void handleSetWarp(Player player, String[] args) {
        if (args.length < 2) {
            player.sendMessage("§cUsage: /lands setwarp <warpname>");
            return;
        }
        LandData land = landManager.getLandAt(player.getLocation());
        if (land == null || !land.hasAccess(player.getUniqueId())) {
            player.sendMessage(plugin.msg("warp-stand-inside", "&cYou must be standing in an accessible land to set a warp."));
            return;
        }
        String warpName = args[1].toLowerCase(Locale.ROOT);
        land.getWarps().put(warpName, player.getLocation().clone());
        landManager.saveLands();
        player.sendMessage(plugin.msg("warp-set", "&aLand warp &e%warp% &aset.")
                .replace("%warp%", warpName));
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
                player.sendMessage(plugin.msg("warp-teleported", "&aTeleported to land warp &e%warp%&a.")
                        .replace("%warp%", warpName));
                return;
            }
        }
        player.sendMessage(plugin.msg("warp-not-found", "&cNo accessible land warp found with that name."));
    }

    private void handleStorage(Player player, String[] args) {
        boolean storageEnabled = plugin.getConfig().getBoolean("lands.storage-enabled", true);
        if (!storageEnabled) {
            player.sendMessage(plugin.msg("storage-disabled", "&cLand storage is currently disabled."));
            return;
        }

        int storageIndex = 1;
        if (args.length >= 2) {
            try {
                storageIndex = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
    
