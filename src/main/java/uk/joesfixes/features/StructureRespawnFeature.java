package uk.joesfixes.features;

import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.Chunk;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.generator.structure.GeneratedStructure;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public final class StructureRespawnFeature implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey lastRespawnKey;

    public StructureRespawnFeature(JavaPlugin plugin) {
        this.plugin = plugin;
        lastRespawnKey = new NamespacedKey(plugin, "structure_mob_respawn_ms");
    }

    @EventHandler
    public void onStructureChunkLoad(ChunkLoadEvent event) {
        if (event.isNewChunk()) return;
        for (GeneratedStructure structure : event.getChunk().getStructures()) {
            List<EntityType> types = typesFor(structure.getStructure().getKey().getKey());
            if (!types.isEmpty()) respawnIfNeeded(event.getChunk().getWorld(), structure, types);
        }
    }

    private List<EntityType> typesFor(String key) {
        String id = key.toLowerCase(java.util.Locale.ROOT);
        List<EntityType> result = new ArrayList<>();
        if (id.equals("end_city")) result.add(EntityType.SHULKER);
        else if (id.equals("bastion_remnant")) {
            result.add(EntityType.PIGLIN_BRUTE);
            result.add(EntityType.PIGLIN);
        } else if (id.equals("mansion")) {
            result.add(EntityType.EVOKER);
            result.add(EntityType.VINDICATOR);
            result.add(EntityType.ALLAY);
        } else if (id.equals("pillager_outpost")) result.add(EntityType.ALLAY);
        else if (id.equals("village_desert")) result.add(EntityType.CAMEL);
        return result;
    }

    private void respawnIfNeeded(World world, GeneratedStructure structure, List<EntityType> types) {
        long interval = Math.max(60L, plugin.getConfig().getLong("structure-respawn-interval-seconds", 600L)) * 1000L;
        long now = System.currentTimeMillis();
        long last = structure.getPersistentDataContainer().getOrDefault(lastRespawnKey, PersistentDataType.LONG, 0L);
        if (now - last < interval) return;
        BoundingBox box = structure.getBoundingBox();
        boolean spawnedAny = false;
        for (EntityType type : types) {
            if (hasEntity(world, box, type)) continue;
            Location spawn = findSpawnLocation(world, box);
            if (spawn == null) continue;
            world.spawnEntity(spawn, type);
            spawnedAny = true;
        }
        // Persist the check time even when no spawn was possible, preventing repeated scans/spawn attempts on every chunk load.
        structure.getPersistentDataContainer().set(lastRespawnKey, PersistentDataType.LONG, now);
    }

    private boolean hasEntity(World world, BoundingBox box, EntityType type) {
        double x = (box.getMinX() + box.getMaxX()) / 2.0;
        double z = (box.getMinZ() + box.getMaxZ()) / 2.0;
        double y = (box.getMinY() + box.getMaxY()) / 2.0;
        double radiusX = Math.max(2.0, (box.getMaxX() - box.getMinX()) / 2.0 + 2.0);
        double radiusY = Math.max(4.0, (box.getMaxY() - box.getMinY()) / 2.0 + 2.0);
        double radiusZ = Math.max(2.0, (box.getMaxZ() - box.getMinZ()) / 2.0 + 2.0);
        return !world.getNearbyEntities(new Location(world, x, y, z), radiusX, radiusY, radiusZ,
                entity -> entity.getType() == type).isEmpty();
    }

    private Location findSpawnLocation(World world, BoundingBox box) {
        for (int attempt = 0; attempt < 24; attempt++) {
            int x = (int) Math.floor(ThreadLocalRandom.current().nextDouble(box.getMinX(), box.getMaxX() + 1));
            int z = (int) Math.floor(ThreadLocalRandom.current().nextDouble(box.getMinZ(), box.getMaxZ() + 1));
            int y = world.getHighestBlockYAt(x, z) + 1;
            if (y < world.getMinHeight() || y + 1 >= world.getMaxHeight()) continue;
            if (!world.getBlockAt(x, y, z).isEmpty() || !world.getBlockAt(x, y + 1, z).isEmpty()) continue;
            if (world.getBlockAt(x, y - 1, z).isPassable()) continue;
            return new Location(world, x + .5, y, z + .5);
        }
        return null;
    }
}
