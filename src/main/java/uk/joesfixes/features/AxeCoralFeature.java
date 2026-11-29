package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;

import java.util.concurrent.ThreadLocalRandom;

public final class AxeCoralFeature implements Listener {
    private final org.bukkit.plugin.java.JavaPlugin plugin;
    public AxeCoralFeature(org.bukkit.plugin.java.JavaPlugin plugin) { this.plugin = plugin; }
    private static final String[] CORAL = {"TUBE", "BRAIN", "BUBBLE", "FIRE", "HORN"};

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void axeStripMushroomBlocks(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        ItemStack tool = event.getItem();
        if (block == null || tool == null || !tool.getType().name().endsWith("_AXE")) return;
        if (block.getType() != Material.BROWN_MUSHROOM_BLOCK && block.getType() != Material.RED_MUSHROOM_BLOCK) return;
        if (!ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), block.getLocation(), Material.MUSHROOM_STEM)) return;
        event.setCancelled(true);
        block.setType(Material.MUSHROOM_STEM, true);
        damageAxe(tool, event.getPlayer());
        block.getWorld().playSound(block.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, .7f, .8f);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void bonemealCoralTree(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || held == null || held.getType() != Material.BONE_MEAL || !isCoral(clicked.getType())) return;
        Block anchor = findCoralAnchor(clicked);
        if (anchor == null) return;
        event.setCancelled(true);
        String coral = CORAL[ThreadLocalRandom.current().nextInt(CORAL.length)];
        Material coralBlock = Material.valueOf(coral + "_CORAL_BLOCK");
        Material coralFan = Material.valueOf(coral + "_CORAL_FAN");
        int placed = 0;
        for (int attempt = 0; attempt < 18 && placed < 6; attempt++) {
            int dx = ThreadLocalRandom.current().nextInt(-2, 3);
            int dy = ThreadLocalRandom.current().nextInt(0, 3);
            int dz = ThreadLocalRandom.current().nextInt(-2, 3);
            Block target = anchor.getRelative(dx, dy, dz);
            if (target.getType() != Material.WATER || !target.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid()
                    || !ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), target.getLocation(), coralBlock)) continue;
            target.setType(coralBlock, false);
            Block fanBlock = target.getRelative(org.bukkit.block.BlockFace.UP);
            if (fanBlock.getType() == Material.WATER) {
                fanBlock.setType(coralFan, false);
                BlockData data = fanBlock.getBlockData();
                if (data instanceof Waterlogged waterlogged) waterlogged.setWaterlogged(true);
                fanBlock.setBlockData(data, false);
            }
            placed++;
        }
        if (placed > 0) held.setAmount(held.getAmount() - 1);
        clicked.getWorld().playEffect(clicked.getLocation(), org.bukkit.Effect.BONE_MEAL_USE, 0);
    }

    private boolean isCoral(Material material) {
        String name = material.name();
        return name.contains("CORAL") && (name.endsWith("_CORAL_BLOCK") || name.endsWith("_CORAL_FAN") || name.endsWith("_CORAL_WALL_FAN") || name.endsWith("_CORAL"));
    }

    private Block findCoralAnchor(Block clicked) {
        if (clicked.getType().name().endsWith("_CORAL_BLOCK") || clicked.getType().name().endsWith("_CORAL")) return clicked;
        for (org.bukkit.block.BlockFace face : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.UP, org.bukkit.block.BlockFace.DOWN, org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
            Block relative = clicked.getRelative(face);
            if (relative.getType().name().endsWith("_CORAL_BLOCK")) return relative;
        }
        return null;
    }

    private void damageAxe(ItemStack axe, org.bukkit.entity.Player player) {
        if (!(axe.getItemMeta() instanceof Damageable meta)) return;
        int damage = meta.getDamage() + 1;
        if (damage >= axe.getType().getMaxDurability()) player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        else { meta.setDamage(damage); axe.setItemMeta(meta); }
    }
}
