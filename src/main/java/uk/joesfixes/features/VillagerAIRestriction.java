package uk.joesfixes.features;

import io.papermc.paper.event.entity.EntityMoveEvent;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class VillagerAIRestriction implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey disabledKey;
    public VillagerAIRestriction(JavaPlugin plugin) {
        this.plugin = plugin;
        disabledKey = new NamespacedKey(plugin, "villager_ai_disabled_1x1");
    }

    @EventHandler
    public void onVillagerSpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof Villager villager) plugin.getServer().getScheduler().runTask(plugin, () -> update(villager));
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        for (Entity entity : event.getChunk().getEntities()) if (entity instanceof Villager villager)
            plugin.getServer().getScheduler().runTask(plugin, () -> update(villager));
    }

    @EventHandler
    public void onVillagerMove(EntityMoveEvent event) {
        if (event.getEntity() instanceof Villager villager && event.hasChangedBlock()) update(villager);
    }

    @EventHandler
    public void onNearbyBlockBreak(BlockBreakEvent event) { plugin.getServer().getScheduler().runTask(plugin, () -> updateNearby(event.getBlock())); }

    @EventHandler
    public void onNearbyBlockPlace(BlockPlaceEvent event) { plugin.getServer().getScheduler().runTask(plugin, () -> updateNearby(event.getBlockPlaced())); }

    private void updateNearby(Block block) {
        for (Entity entity : block.getWorld().getNearbyEntities(block.getLocation().add(.5,.5,.5), 3, 3, 3))
            if (entity instanceof Villager villager) update(villager);
    }

    private void update(Villager villager) {
        if (!villager.isValid()) return;
        boolean enclosed = isOneBlockCell(villager.getLocation().getBlock());
        var pdc = villager.getPersistentDataContainer();
        boolean changedByPlugin = pdc.has(disabledKey, PersistentDataType.BYTE);
        if (enclosed && villager.hasAI()) {
            villager.setAI(false);
            pdc.set(disabledKey, PersistentDataType.BYTE, (byte) 1);
        } else if (!enclosed && changedByPlugin) {
            villager.setAI(true);
            pdc.remove(disabledKey);
        }
    }

    public void scanLoadedChunks() {
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            for (org.bukkit.Chunk chunk : world.getLoadedChunks()) {
                for (Entity entity : chunk.getEntities()) if (entity instanceof Villager villager) update(villager);
            }
        }
    }

    public void restoreAll() {
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof Villager villager)) continue;
                if (!villager.getPersistentDataContainer().has(disabledKey, PersistentDataType.BYTE)) continue;
                villager.setAI(true);
                villager.getPersistentDataContainer().remove(disabledKey);
            }
        }
    }

    private boolean isOneBlockCell(Block block) {
        if (!block.getType().isAir() && block.getType().isSolid()) return false;
        for (org.bukkit.block.BlockFace face : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
            if (!block.getRelative(face).getType().isSolid()) return false;
        }
        return block.getRelative(org.bukkit.block.BlockFace.UP).getType().isSolid()
                && block.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid();
    }
}
