package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import io.papermc.paper.event.entity.ShulkerDuplicateEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;

public final class ServerRestrictions implements Listener {
    private final JavaPlugin plugin;
    public ServerRestrictions(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventShulkerDuplication(ShulkerDuplicateEvent event) { event.setCancelled(true); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventStackedRaids(RaidTriggerEvent event) {
        boolean active = event.getWorld().getRaids().stream().anyMatch(raid -> raid != event.getRaid() && raid.isStarted());
        if (active) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "There is already an active raid in this world.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void stopTntPistonDuping(BlockPistonExtendEvent event) {
        if (movesTntOrDuper(event.getBlocks())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void stopTntPistonDupingRetract(BlockPistonRetractEvent event) {
        if (movesTntOrDuper(event.getBlocks())) event.setCancelled(true);
    }

    private boolean movesTntOrDuper(java.util.List<Block> blocks) {
        for (Block block : blocks) {
            if (block.getType() == Material.TNT) return true;
            if (block.getType() != Material.SLIME_BLOCK && block.getType() != Material.HONEY_BLOCK) continue;
            for (org.bukkit.block.BlockFace face : org.bukkit.block.BlockFace.values()) {
                if (face == org.bukkit.block.BlockFace.SELF || face == org.bukkit.block.BlockFace.UP
                        || face == org.bukkit.block.BlockFace.DOWN || face == org.bukkit.block.BlockFace.NORTH
                        || face == org.bukkit.block.BlockFace.SOUTH || face == org.bukkit.block.BlockFace.EAST
                        || face == org.bukkit.block.BlockFace.WEST) {
                    if (block.getRelative(face).getType() == Material.TNT) return true;
                }
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableGrowthNearAfk(BlockGrowEvent event) {
        if (nearAfk(event.getBlock().getLocation(), afkRadius())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableSpreadNearAfk(BlockSpreadEvent event) {
        if (nearAfk(event.getBlock().getLocation(), afkRadius())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableBlockFormNearAfk(BlockFormEvent event) {
        if (nearAfk(event.getBlock().getLocation(), 16)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableCookingNearAfk(BlockCookEvent event) {
        if (nearAfk(event.getBlock().getLocation(), 16)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableNaturalMobsNearAfk(CreatureSpawnEvent event) {
        if (event.getSpawnReason() == CreatureSpawnEvent.SpawnReason.NATURAL && nearAfk(event.getLocation(), afkRadius())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableEntityBlockChangesNearAfk(EntityChangeBlockEvent event) {
        if (nearAfk(event.getBlock().getLocation(), 16)) event.setCancelled(true);
    }

    private double afkRadius() { return Math.max(1.0, plugin.getConfig().getDouble("limits.afk-processing-radius", 16.0)); }

    private boolean nearAfk(Location location, double radius) {
        double distance = radius * radius;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld().equals(location.getWorld()) && player.getLocation().distanceSquared(location) <= distance && isAfk(player)) return true;
        }
        return false;
    }

    private boolean isAfk(Player player) {
        Plugin essentials = Bukkit.getPluginManager().getPlugin("Essentials");
        if (essentials != null) {
            try {
                Method getUser = essentials.getClass().getMethod("getUser", Player.class);
                Object user = getUser.invoke(essentials, player);
                if (user != null) return Boolean.TRUE.equals(user.getClass().getMethod("isAfk").invoke(user));
            } catch (ReflectiveOperationException ignored) { }
        }
        return player.getMetadata("afk").stream().anyMatch(value -> value.asBoolean());
    }
}
