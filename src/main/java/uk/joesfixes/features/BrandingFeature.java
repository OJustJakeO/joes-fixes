package uk.joesfixes.features;

import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Shows project attribution to server operators when they join.
 */
public final class BrandingFeature implements Listener {
    private final JavaPlugin plugin;

    public BrandingFeature(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void announceBrandingToOperators(PlayerJoinEvent event) {
        if (!event.getPlayer().isOp() && !event.getPlayer().hasPermission("joesfixes.admin")) return;

        event.getPlayer().sendMessage(ChatColor.GOLD + "" + ChatColor.BOLD + "Joe's Fix's loaded"
                + ChatColor.RESET + ChatColor.GRAY + " — Made by "
                + ChatColor.AQUA + "FishCrazy004"
                + ChatColor.GRAY + ". Any issues? Contact "
                + ChatColor.AQUA + "just_jake"
                + ChatColor.GRAY + " on Discord.");
    }
}
