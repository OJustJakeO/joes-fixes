package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.MultipleFacing;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class WorldFeatures implements Listener {
    private final JavaPlugin plugin;
    public WorldFeatures(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void spongeAbsorbsLava(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack held = event.getItem();
        if (held == null || (held.getType() != Material.SPONGE && held.getType() != Material.WET_SPONGE)) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        int radius = held.getType() == Material.WET_SPONGE ? 4 : 2;
        List<Block> lava = new ArrayList<>();
        for (int x = -radius; x <= radius; x++) for (int y = -radius; y <= radius; y++) for (int z = -radius; z <= radius; z++) {
            Block b = clicked.getRelative(x, y, z);
            if (b.getType() == Material.LAVA) lava.add(b);
        }
        if (lava.isEmpty()) return;
        for (Block b : lava) if (!ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), b.getLocation(), Material.LAVA)) return;
        event.setCancelled(true);
        for (Block b : lava) b.setType(Material.AIR, false);
        held.setAmount(held.getAmount() - 1);
        clicked.getWorld().playSound(clicked.getLocation(), org.bukkit.Sound.BLOCK_SPONGE_ABSORB, 1f, 1f);
        clicked.getWorld().spawnParticle(org.bukkit.Particle.SPLASH, clicked.getLocation().add(.5, .5, .5), 12, .5, .5, .5, .05);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void bonemealVines(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || held == null || held.getType() != Material.BONE_MEAL || clicked.getType() != Material.VINE) return;
        Block below = clicked.getRelative(org.bukkit.block.BlockFace.DOWN);
        if (!below.getType().isAir()) return;
        BlockData copy = clicked.getBlockData().clone();
        if (!(copy instanceof MultipleFacing faces)) return;
        boolean hasSupport = false;
        for (org.bukkit.block.BlockFace face : faces.getFaces()) {
            if (face == org.bukkit.block.BlockFace.UP || face == org.bukkit.block.BlockFace.DOWN) continue;
            if (below.getRelative(face).getType().isSolid()) hasSupport = true;
        }
        if (!hasSupport || !ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), below.getLocation(), Material.VINE)) return;
        event.setCancelled(true);
        below.setBlockData(copy, true);
        held.setAmount(held.getAmount() - 1);
        clicked.getWorld().playEffect(clicked.getLocation(), org.bukkit.Effect.BONE_MEAL_USE, 0);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void bonemealWitherRose(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || clicked.getType() != Material.WITHER_ROSE || held == null || held.getType() != Material.BONE_MEAL) return;
        event.setCancelled(true);
        int placed = 0;
        for (int i = 0; i < 16 && placed < 4; i++) {
            int dx = org.bukkit.util.NumberConversions.floor(Math.random() * 7) - 3;
            int dz = org.bukkit.util.NumberConversions.floor(Math.random() * 7) - 3;
            Block soil = clicked.getRelative(dx, 0, dz);
            Block plant = soil.getRelative(org.bukkit.block.BlockFace.UP);
            if (!plant.getType().isAir() || !isRoseSoil(soil.getType())
                    || !ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), plant.getLocation(), Material.WITHER_ROSE)) continue;
            plant.setType(Material.WITHER_ROSE, true);
            placed++;
        }
        if (placed > 0) held.setAmount(held.getAmount() - 1);
        clicked.getWorld().playEffect(clicked.getLocation(), org.bukkit.Effect.BONE_MEAL_USE, 0);
    }

    private boolean isRoseSoil(Material type) {
        return type == Material.GRASS_BLOCK || type == Material.DIRT || type == Material.COARSE_DIRT
                || type == Material.PODZOL || type == Material.ROOTED_DIRT || type == Material.MOSS_BLOCK
                || type == Material.MYCELIUM || type == Material.FARMLAND;
    }
}
