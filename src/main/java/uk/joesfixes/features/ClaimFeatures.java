package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Chest;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.block.Action;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

public final class ClaimFeatures implements Listener {
    private final JavaPlugin plugin;

    public ClaimFeatures(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void publicContainerBypass(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        BlockState state = event.getClickedBlock().getState();
        if (!(state instanceof Container container) || container.getCustomName() == null) return;
        if (container.getCustomName().trim().equalsIgnoreCase("public")) event.setCancelled(false);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void publicVillagerBypass(PlayerInteractEntityEvent event) {
        if (event.getRightClicked() instanceof org.bukkit.entity.Villager villager
                && villager.getCustomName() != null && villager.getCustomName().trim().equalsIgnoreCase("public")) event.setCancelled(false);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void naturalLootChestOwnerOnly(BlockBreakEvent event) {
        if (!(event.getBlock().getState() instanceof Chest chest) || chest.getLootTable() == null) return;
        Object claim = claimAt(event.getBlock().getLocation());
        if (claim == null) return;
        UUID owner = ownerId(claim);
        if (owner != null && !owner.equals(event.getPlayer().getUniqueId())
                && !event.getPlayer().hasPermission("griefprevention.ignoreclaims")) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "Only this claim's owner can break naturally generated loot chests.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectNamedMobsInClaims(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity mob) || !(event.getDamager() instanceof Player player)) return;
        String name = mob.getCustomName();
        if (name == null || !isProtectedName(name)) return;
        if (!plugin.getConfig().getBoolean("features.named-mob-claim-protection", true)) return;
        Object claim = claimAt(mob.getLocation());
        if (claim == null || player.hasPermission("griefprevention.ignoreclaims")) return;
        try {
            Method allowAccess = claim.getClass().getMethod("allowAccess", Player.class);
            Object denial = allowAccess.invoke(claim, player);
            if (denial != null) {
                event.setCancelled(true);
                player.sendMessage(org.bukkit.ChatColor.RED + "This named mob is protected by the claim.");
            }
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Could not check GriefPrevention claim trust for protected mob: " + ex.getMessage());
        }
    }

    private boolean isProtectedName(String value) {
        String n = value.trim().toLowerCase(java.util.Locale.ROOT);
        return n.equals("muted") || n.equals("silenced") || n.equals("silent") || n.equals("silence me")
                || n.equals("protected") || n.equals("protect me");
    }

    private Object claimAt(org.bukkit.Location location) {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return null;
        try {
            Class<?> gpClass = Class.forName("me.ryanhamshire.GriefPrevention.GriefPrevention");
            Field instanceField = gpClass.getField("instance");
            Object instance = instanceField.get(null);
            Field dataStoreField = gpClass.getField("dataStore");
            Object dataStore = dataStoreField.get(instance);
            Method getClaim = dataStore.getClass().getMethod("getClaimAt", org.bukkit.Location.class, boolean.class, Class.forName("me.ryanhamshire.GriefPrevention.Claim"));
            return getClaim.invoke(dataStore, location, true, null);
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("GriefPrevention API lookup failed: " + ex.getMessage());
            return null;
        }
    }

    private UUID ownerId(Object claim) {
        try {
            Object value = claim.getClass().getMethod("getOwnerID").invoke(claim);
            return value instanceof UUID uuid ? uuid : null;
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Could not read claim owner: " + ex.getMessage());
            return null;
        }
    }
}
