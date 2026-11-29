package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Beacon;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockRedstoneEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import java.util.HashSet;
import java.util.Set;
import org.bukkit.plugin.java.JavaPlugin;

public final class BeaconFeature implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey controlledKey;
    private final NamespacedKey savedPrimaryKey;
    private final NamespacedKey savedSecondaryKey;
    private final Set<String> pendingEvaluations = new HashSet<>();

    public BeaconFeature(JavaPlugin plugin) {
        this.plugin = plugin;
        controlledKey = new NamespacedKey(plugin, "beacon_redstone_controlled");
        savedPrimaryKey = new NamespacedKey(plugin, "beacon_saved_primary");
        savedSecondaryKey = new NamespacedKey(plugin, "beacon_saved_secondary");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void redstoneTogglesBeacon(BlockRedstoneEvent event) {
        Block block = event.getBlock();
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            Block nearby = block.getRelative(x, y, z);
            if (nearby.getType() != Material.BEACON || !(nearby.getState() instanceof Beacon beacon)) continue;
            beacon.getPersistentDataContainer().set(controlledKey, PersistentDataType.BYTE, (byte) 1);
            beacon.update(true, false);
            scheduleEvaluate(nearby);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void blockAboveBeaconControlsBeam(BlockPhysicsEvent event) {
        Block changed = event.getBlock();
        Block beacon = changed.getType() == Material.BEACON ? changed : changed.getRelative(org.bukkit.block.BlockFace.DOWN);
        if (beacon.getType() == Material.BEACON) scheduleEvaluate(beacon);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beaconBlockPlaced(BlockPlaceEvent event) {
        Block placed = event.getBlockPlaced();
        Block beacon = placed.getType() == Material.BEACON ? placed : placed.getRelative(org.bukkit.block.BlockFace.DOWN);
        if (beacon.getType() == Material.BEACON) plugin.getServer().getScheduler().runTask(plugin, () -> evaluate(beacon));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void beaconBlockBroken(BlockBreakEvent event) {
        Block broken = event.getBlock();
        Block beacon = broken.getType() == Material.BEACON ? broken : broken.getRelative(org.bukkit.block.BlockFace.DOWN);
        if (beacon.getType() == Material.BEACON) plugin.getServer().getScheduler().runTask(plugin, () -> evaluate(beacon));
    }

    private void scheduleEvaluate(Block block) {
        String key = block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
        if (!pendingEvaluations.add(key)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            pendingEvaluations.remove(key);
            evaluate(block);
        });
    }

    private void evaluate(Block block) {
        if (block.getType() != Material.BEACON || !(block.getState() instanceof Beacon beacon)) return;
        var pdc = beacon.getPersistentDataContainer();
        boolean obstructed = block.getRelative(org.bukkit.block.BlockFace.UP).getType().isOccluding();
        boolean powered = block.getBlockPower() > 0;
        boolean controlled = pdc.has(controlledKey, PersistentDataType.BYTE);
        boolean disable = obstructed || (controlled && !powered);
        if (disable) {
            if (beacon.getPrimaryEffect() != null) pdc.set(savedPrimaryKey, PersistentDataType.STRING, beacon.getPrimaryEffect().getType().getName());
            if (beacon.getSecondaryEffect() != null) pdc.set(savedSecondaryKey, PersistentDataType.STRING, beacon.getSecondaryEffect().getType().getName());
            beacon.setPrimaryEffect(null);
            beacon.setSecondaryEffect(null);
            beacon.update(true, false);
        } else if (!controlled || powered) {
            String primary = pdc.get(savedPrimaryKey, PersistentDataType.STRING);
            String secondary = pdc.get(savedSecondaryKey, PersistentDataType.STRING);
            PotionEffectType primaryType = primary == null ? null : PotionEffectType.getByName(primary);
            PotionEffectType secondaryType = secondary == null ? null : PotionEffectType.getByName(secondary);
            if (primaryType != null || secondaryType != null) {
                beacon.setPrimaryEffect(primaryType);
                beacon.setSecondaryEffect(secondaryType);
                beacon.update(true, false);
            }
        }
    }
}
