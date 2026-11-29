package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
import org.bukkit.block.Chest;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Villager;
import org.bukkit.event.Event;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.block.Action;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

public final class ClaimFeatures implements Listener {
    private final JavaPlugin plugin;

    public ClaimFeatures(JavaPlugin plugin) {
        this.plugin = plugin;
        registerGriefPreventionPermissionHook();
    }

    /*
     * Use GriefPrevention's own permission-check event rather than clearing a
     * PlayerInteractEvent's cancelled flag. This grants the named-public rule
     * only for GP's claim permission decision and preserves other plugin
     * protections/cancellations.
     */
    @SuppressWarnings("unchecked")
    private void registerGriefPreventionPermissionHook() {
        if (Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return;
        try {
            Class<?> raw = Class.forName("me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent");
            Class<? extends Event> eventClass = raw.asSubclass(Event.class);
            EventExecutor executor = (listener, event) -> handleGriefPreventionPermission(event);
            Bukkit.getPluginManager().registerEvent(eventClass, this, EventPriority.HIGHEST, executor, plugin, false);
            plugin.getLogger().info("GriefPrevention public-container permission hook registered.");
        } catch (ReflectiveOperationException | IllegalArgumentException ex) {
            plugin.getLogger().warning("Could not register GriefPrevention public-container hook: " + ex.getMessage());
        }
    }

    private void handleGriefPreventionPermission(Event event) {
        if (!plugin.getConfig().getBoolean("features.claim-integration", true)
                || !plugin.getConfig().getBoolean("features.public-containers", true)) return;
        try {
            Method getRequiredPermission = event.getClass().getMethod("getRequiredPermission");
            Method getTriggeringEvent = event.getClass().getMethod("getTriggeringEvent");
            Method setDenialReason = event.getClass().getMethod("setDenialReason", java.util.function.Supplier.class);
            String permission = String.valueOf(getRequiredPermission.invoke(event)).toUpperCase(java.util.Locale.ROOT);
            Event triggering = (Event) getTriggeringEvent.invoke(event);
            boolean publicContainer = false;
            boolean publicVillager = false;
            if (triggering instanceof PlayerInteractEvent interact && interact.getAction() == Action.RIGHT_CLICK_BLOCK
                    && interact.getClickedBlock() != null) {
                BlockState state = interact.getClickedBlock().getState();
                publicContainer = state instanceof Container container && container.getCustomName() != null
                        && container.getCustomName().trim().equalsIgnoreCase("public");
            } else if (triggering instanceof PlayerInteractEntityEvent interact
                    && interact.getRightClicked() instanceof Villager villager) {
                publicVillager = villager.getCustomName() != null && villager.getCustomName().trim().equalsIgnoreCase("public");
            }
            boolean containerPermission = permission.equals("CONTAINER") || permission.equals("INVENTORY");
            boolean accessPermission = permission.equals("ACCESS");
            if ((publicContainer && containerPermission) || (publicVillager && (containerPermission || accessPermission))) {
                setDenialReason.invoke(event, new Object[]{null});
            }
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("Could not apply GriefPrevention public permission: " + ex.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void naturalLootChestOwnerOnly(BlockBreakEvent event) {
        if (!(event.getBlock().getState() instanceof Chest chest) || chest.getLootTable() == null) return;
        Object claim = claimAt(event.getBlock().getLocation());
        if (claim == null) return;
        if (claim == LookupFailure.INSTANCE) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "Claim ownership could not be verified; chest breaking is blocked for safety.");
            return;
        }
        UUID owner = ownerId(claim);
        if (owner == null || !owner.equals(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "Only this claim's owner can break naturally generated loot chests.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectNamedMobsInClaims(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof LivingEntity mob)) return;
        Player player = null;
        if (event.getDamager() instanceof Player direct) player = direct;
        else if (event.getDamager() instanceof org.bukkit.entity.Projectile projectile
                && projectile.getShooter() instanceof Player shooter) player = shooter;
        if (player == null) return;
        String name = mob.getCustomName();
        if (name == null || !isProtectedName(name)) return;
        if (!plugin.getConfig().getBoolean("features.named-mob-claim-protection", true)) return;
        Object claim = claimAt(mob.getLocation());
        if (claim == null) return;
        if (claim == LookupFailure.INSTANCE) {
            event.setCancelled(true);
            player.sendMessage(org.bukkit.ChatColor.RED + "Claim permissions could not be verified; this named mob is protected for safety.");
            return;
        }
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
        if (!plugin.getConfig().getBoolean("features.claim-integration", true)
                || Bukkit.getPluginManager().getPlugin("GriefPrevention") == null) return null;
        try {
            Class<?> gpClass = Class.forName("me.ryanhamshire.GriefPrevention.GriefPrevention");
            Field instanceField = gpClass.getField("instance");
            Object instance = instanceField.get(null);
            Field dataStoreField = gpClass.getField("dataStore");
            Object dataStore = dataStoreField.get(instance);
            Method getClaim = dataStore.getClass().getMethod("getClaimAt", org.bukkit.Location.class, boolean.class, Class.forName("me.ryanhamshire.GriefPrevention.Claim"));
            return getClaim.invoke(dataStore, location, true, null);
        } catch (ReflectiveOperationException ex) {
            plugin.getLogger().warning("GriefPrevention API lookup failed; claim-sensitive action will fail closed: " + ex.getMessage());
            return LookupFailure.INSTANCE;
        }
    }

    private enum LookupFailure { INSTANCE }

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
