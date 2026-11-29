package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

public final class ClaimProtection {
    private ClaimProtection() {}

    public static boolean canPlayerBuild(JavaPlugin plugin, Player player, Location location, Material material) {
        if (!plugin.getConfig().getBoolean("features.claim-integration", true)
                || Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return true;
        try {
            Object claim = claimAt(plugin, location);
            if (claim == null) return true;
            Method allowBuild = claim.getClass().getMethod("allowBuild", Player.class, Material.class);
            return allowBuild.invoke(claim, player, material) == null;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            plugin.getLogger().warning("Claim build check failed; blocking custom block change for safety: " + ex.getMessage());
            return false;
        }
    }

    public static boolean isClaimed(JavaPlugin plugin, Location location) {
        if (!plugin.getConfig().getBoolean("features.claim-integration", true)
                || Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return false;
        try {
            return claimAt(plugin, location) != null;
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Claim lookup failed; treating location as claimed for safety: " + ex.getMessage());
            return true;
        }
    }

    private static Object claimAt(JavaPlugin plugin, Location location) {
        try {
            Class<?> gpClass = Class.forName("me.ryanhamshire.GriefPrevention.GriefPrevention");
            Object instance = gpClass.getField("instance").get(null);
            Object dataStore = gpClass.getField("dataStore").get(instance);
            Class<?> claimClass = Class.forName("me.ryanhamshire.GriefPrevention.Claim");
            Method getClaim = dataStore.getClass().getMethod("getClaimAt", Location.class, boolean.class, claimClass);
            return getClaim.invoke(dataStore, location, true, null);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
