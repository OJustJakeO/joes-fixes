package uk.joesfixes.commands;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

public final class SpecialBreakCommand {
    private final JavaPlugin plugin;
    public SpecialBreakCommand(JavaPlugin plugin) { this.plugin = plugin; }

    public boolean execute(Player player) {
        Block target = player.getTargetBlockExact(6);
        if (target == null || target.getType().isAir()) {
            player.sendMessage(ChatColor.RED + "Look at the block you want to break (within 6 blocks).");
            return true;
        }
        List<String> allowed = plugin.getConfig().getStringList("special-break.blocks");
        if (allowed.isEmpty()) allowed = List.of("SPAWNER", "END_PORTAL_FRAME", "BUDDING_AMETHYST", "TRIAL_SPAWNER", "VAULT");
        if (!allowed.contains(target.getType().name())) {
            player.sendMessage(ChatColor.RED + "That block is not configured for special breaking.");
            return true;
        }
        Object claim = claimAt(target.getLocation());
        if (claim == null || !player.getUniqueId().equals(ownerId(claim))) {
            player.sendMessage(ChatColor.RED + "You must own the claim containing this block to use this command.");
            return true;
        }
        boolean broken = target.breakNaturally(player.getInventory().getItemInMainHand());
        if (broken) player.sendMessage(ChatColor.GREEN + "Special block broken.");
        else player.sendMessage(ChatColor.RED + "That block could not be broken.");
        return true;
    }

    private Object claimAt(org.bukkit.Location location) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return null;
        try {
            Class<?> gp = Class.forName("me.ryanhamshire.GriefPrevention.GriefPrevention");
            Object instance = gp.getField("instance").get(null);
            Object store = gp.getField("dataStore").get(instance);
            Class<?> claimClass = Class.forName("me.ryanhamshire.GriefPrevention.Claim");
            Method method = store.getClass().getMethod("getClaimAt", org.bukkit.Location.class, boolean.class, claimClass);
            return method.invoke(store, location, true, null);
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Special break claim lookup failed: " + ex.getMessage());
            return null;
        }
    }

    private UUID ownerId(Object claim) {
        try {
            Object owner = claim.getClass().getMethod("getOwnerID").invoke(claim);
            return owner instanceof UUID uuid ? uuid : null;
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Special break could not read claim owner: " + ex.getMessage());
            return null;
        }
    }
}
