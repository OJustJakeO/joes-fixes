package uk.joesfixes.features;

import org.bukkit.entity.Allay;
import org.bukkit.entity.IronGolem;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

public final class SpawnRules implements Listener {
    private record GolemSpawn(org.bukkit.Location location, long time) {}
    private final JavaPlugin plugin;
    private final Deque<GolemSpawn> recentGolems = new ArrayDeque<>();

    public SpawnRules(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void spawnLimits(CreatureSpawnEvent event) {
        var entity = event.getEntity();
        var reason = event.getSpawnReason();
        if (entity instanceof org.bukkit.entity.Bat) {
            LocalDate date = LocalDate.now();
            boolean halloween = date.getMonthValue() == 10 && date.getDayOfMonth() == 31;
            boolean halloweenOnly = plugin.getConfig().getBoolean("features.halloween-bats-only", true);
            if (event.getLocation().getY() <= event.getLocation().getWorld().getSeaLevel() || (halloweenOnly && !halloween)) {
                event.setCancelled(true);
            }
            return;
        }
        if (entity.getType() == org.bukkit.entity.EntityType.PILLAGER && reason == CreatureSpawnEvent.SpawnReason.PATROL) {
            event.setCancelled(true);
            return;
        }
        if (entity.getType() == org.bukkit.entity.EntityType.ZOMBIFIED_PIGLIN && reason == CreatureSpawnEvent.SpawnReason.NETHER_PORTAL) {
            event.setCancelled(true);
            return;
        }
        if (entity instanceof IronGolem) {
            long now = System.currentTimeMillis();
            long windowMillis = Math.max(1L, plugin.getConfig().getLong("limits.iron-golems.window-seconds", 60L)) * 1000L;
            double radius = Math.max(1.0, plugin.getConfig().getDouble("limits.iron-golems.radius", 112.0));
            int cap = Math.max(1, plugin.getConfig().getInt("limits.iron-golems.amount", 10));
            Iterator<GolemSpawn> iterator = recentGolems.iterator();
            while (iterator.hasNext()) if (now - iterator.next().time() > windowMillis) iterator.remove();
            long withinRadius = recentGolems.stream().filter(record -> record.location().getWorld().equals(event.getLocation().getWorld())
                    && record.location().distanceSquared(event.getLocation()) <= radius * radius).count();
            if (withinRadius >= cap) {
                event.setCancelled(true);
                return;
            }
            recentGolems.addLast(new GolemSpawn(event.getLocation().clone(), now));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void zombiesDoNotTargetVillagers(EntityTargetLivingEntityEvent event) {
        if (event.getEntity() instanceof Zombie && event.getTarget() instanceof Villager) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void disableAllayDuplication(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Allay)) return;
        ItemStack held = event.getHand() == EquipmentSlot.HAND
                ? event.getPlayer().getInventory().getItemInMainHand()
                : event.getPlayer().getInventory().getItemInOffHand();
        if (held.getType() == Material.AMETHYST_SHARD) event.setCancelled(true);
    }
}
