package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Orientable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.java.JavaPlugin;

public final class PortalFeature implements Listener {
    private final JavaPlugin plugin;
    public PortalFeature(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void igniteCryingObsidianPortal(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        ItemStack tool = event.getItem();
        if (tool == null || (tool.getType() != Material.FLINT_AND_STEEL && tool.getType() != Material.FIRE_CHARGE)) return;
        Block clicked = event.getClickedBlock();
        if (clicked == null || !isFrame(clicked.getType())) return;
        Block interior = clicked.getRelative(event.getBlockFace());
        if (!interior.getType().isAir()) return;
        boolean created = tryCreatePortal(interior, true, event.getPlayer()) || tryCreatePortal(interior, false, event.getPlayer());
        if (!created) return;
        event.setCancelled(true);
        if (tool.getType() == Material.FIRE_CHARGE) tool.setAmount(tool.getAmount() - 1);
        else damageFlintAndSteel(tool, event.getPlayer());
        event.getPlayer().playSound(interior.getLocation(), org.bukkit.Sound.ITEM_FLINTANDSTEEL_USE, 1f, 1f);
    }

    private boolean tryCreatePortal(Block clickedInterior, boolean xAxis, org.bukkit.entity.Player player) {
        int clickedX = clickedInterior.getX();
        int clickedY = clickedInterior.getY();
        int clickedZ = clickedInterior.getZ();
        for (int bottomY = clickedY - 3; bottomY <= clickedY; bottomY++) {
            for (int start = (xAxis ? clickedX : clickedZ) - 2; start <= (xAxis ? clickedX : clickedZ) + 1; start++) {
                Block base = clickedInterior.getWorld().getBlockAt(xAxis ? start : clickedX, bottomY, xAxis ? clickedZ : start);
                if (!isFrame(base.getType())) continue;
                boolean valid = true;
                for (int width = 0; width < 4 && valid; width++) {
                    Block bottom = relative(base, xAxis, width, 0);
                    Block top = relative(base, xAxis, width, 4);
                    if (!isFrame(bottom.getType()) || !isFrame(top.getType())) valid = false;
                }
                for (int height = 1; height <= 3 && valid; height++) {
                    if (!isFrame(relative(base, xAxis, 0, height).getType())
                            || !isFrame(relative(base, xAxis, 3, height).getType())) valid = false;
                    for (int width = 1; width <= 2; width++) {
                        Block inner = relative(base, xAxis, width, height);
                        if (!inner.getType().isAir() && inner.getType() != Material.FIRE) valid = false;
                    }
                }
                if (!valid || !inside(clickedInterior, base, xAxis)) continue;
                boolean allowed = true;
                for (int width = 1; width <= 2 && allowed; width++) for (int height = 1; height <= 3; height++) {
                    Block portalBlock = relative(base, xAxis, width, height);
                    if (!ClaimProtection.canPlayerBuild(plugin, player, portalBlock.getLocation(), Material.NETHER_PORTAL)) { allowed = false; break; }
                }
                if (!allowed) continue;
                for (int width = 1; width <= 2; width++) for (int height = 1; height <= 3; height++) {
                    Block portal = relative(base, xAxis, width, height);
                    var data = BukkitPortalData.create(xAxis);
                    portal.setType(Material.NETHER_PORTAL, false);
                    portal.setBlockData(data, false);
                }
                return true;
            }
        }
        return false;
    }

    private Block relative(Block base, boolean xAxis, int width, int height) {
        return base.getRelative(xAxis ? BlockFace.EAST : BlockFace.SOUTH, width).getRelative(BlockFace.UP, height);
    }

    private boolean inside(Block candidate, Block base, boolean xAxis) {
        int along = xAxis ? candidate.getX() - base.getX() : candidate.getZ() - base.getZ();
        int y = candidate.getY() - base.getY();
        int other = xAxis ? candidate.getZ() - base.getZ() : candidate.getX() - base.getX();
        return along >= 1 && along <= 2 && y >= 1 && y <= 3 && other == 0;
    }

    private boolean isFrame(Material material) {
        return material == Material.OBSIDIAN || material == Material.CRYING_OBSIDIAN;
    }

    private void damageFlintAndSteel(ItemStack tool, org.bukkit.entity.Player player) {
        if (!(tool.getItemMeta() instanceof Damageable meta)) return;
        int nextDamage = meta.getDamage() + 1;
        if (nextDamage >= tool.getType().getMaxDurability()) {
            player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
            player.playSound(player.getLocation(), org.bukkit.Sound.ENTITY_ITEM_BREAK, 1f, 1f);
        } else {
            meta.setDamage(nextDamage);
            tool.setItemMeta(meta);
        }
    }

    private static final class BukkitPortalData {
        static org.bukkit.block.data.BlockData create(boolean xAxis) {
            org.bukkit.block.data.BlockData data = org.bukkit.Bukkit.createBlockData(Material.NETHER_PORTAL);
            if (data instanceof Orientable orientable) orientable.setAxis(xAxis ? org.bukkit.Axis.X : org.bukkit.Axis.Z);
            return data;
        }
    }
}
