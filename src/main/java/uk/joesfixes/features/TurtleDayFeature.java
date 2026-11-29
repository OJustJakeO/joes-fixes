package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.TurtleEgg;
import org.bukkit.entity.Ageable;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class TurtleDayFeature implements Listener, Runnable {
    private record EggPosition(UUID world, int x, int y, int z) {}
    private final JavaPlugin plugin;
    private final Set<EggPosition> tracked = new HashSet<>();

    public TurtleDayFeature(JavaPlugin plugin) { this.plugin = plugin; }

    public void scanLoadedChunks() {
        for (World world : Bukkit.getWorlds()) for (Chunk chunk : world.getLoadedChunks()) scanChunk(chunk);
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) { scanChunk(event.getChunk()); }

    @EventHandler
    public void onEggPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() == Material.TURTLE_EGG) add(event.getBlockPlaced());
    }

    @EventHandler
    public void onEggBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() == Material.TURTLE_EGG) remove(event.getBlock());
    }

    private void scanChunk(Chunk chunk) {
        World world = chunk.getWorld();
        int baseX = chunk.getX() << 4;
        int baseZ = chunk.getZ() << 4;
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
            Block top = world.getHighestBlockAt(baseX + x, baseZ + z);
            if (top.getType() == Material.TURTLE_EGG) add(top);
            else if (top.getRelative(org.bukkit.block.BlockFace.UP).getType() == Material.TURTLE_EGG) add(top.getRelative(org.bukkit.block.BlockFace.UP));
        }
    }

    private void add(Block block) { tracked.add(new EggPosition(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ())); }
    private void remove(Block block) { tracked.remove(new EggPosition(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ())); }

    @Override
    public void run() {
        var iterator = tracked.iterator();
        while (iterator.hasNext()) {
            EggPosition position = iterator.next();
            World world = Bukkit.getWorld(position.world());
            if (world == null || !world.isChunkLoaded(position.x() >> 4, position.z() >> 4)) continue;
            Block block = world.getBlockAt(position.x(), position.y(), position.z());
            if (block.getType() != Material.TURTLE_EGG || !(block.getBlockData() instanceof TurtleEgg egg)) {
                iterator.remove();
                continue;
            }
            long time = world.getTime() % 24000L;
            if (time >= 12000L || ThreadLocalRandom.current().nextDouble() >= 0.35) continue;
            if (egg.getHatch() < 2) {
                egg.setHatch(egg.getHatch() + 1);
                block.setBlockData(egg, true);
            } else {
                int eggs = egg.getEggs();
                for (int i = 0; i < eggs; i++) {
                    Entity entity = world.spawnEntity(block.getLocation().add(.5, 0, .5), EntityType.TURTLE);
                    if (entity instanceof Ageable ageable) ageable.setBaby();
                }
                block.setType(Material.AIR, false);
                world.playSound(block.getLocation(), org.bukkit.Sound.ENTITY_TURTLE_HATCH_EGG, 1f, 1f);
                iterator.remove();
            }
        }
    }
}
