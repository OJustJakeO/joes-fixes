package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Levelled;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class PlacementFeatures implements Listener {
    private final JavaPlugin plugin;
    public PlacementFeatures(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void placeCandlesAndPetalsUnsupported(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || held == null) return;
        Material type = held.getType();
        boolean candle = type == Material.CANDLE || type.name().endsWith("_CANDLE");
        boolean petals = type == Material.PINK_PETALS;
        if (!candle && !petals) return;
        Block target = clicked.getRelative(event.getBlockFace());
        if (!target.getType().isAir() || !ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), target.getLocation(), type)) return;
        event.setCancelled(true);
        target.setType(type, false);
        held.setAmount(held.getAmount() - 1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void retainUnsupportedCandleOrPetals(BlockPhysicsEvent event) {
        Material type = event.getBlock().getType();
        boolean candle = type == Material.CANDLE || type.name().endsWith("_CANDLE");
        if ((candle || type == Material.PINK_PETALS) && !event.getBlock().getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void oxidizeCopperWithCauldronWater(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block clicked = event.getClickedBlock();
        ItemStack held = event.getItem();
        if (clicked == null || clicked.getType() != Material.WATER_CAULDRON || held == null) return;
        if (!(clicked.getBlockData() instanceof Levelled levelled) || levelled.getLevel() < 1) return;
        Material next = switch (held.getType()) {
            case COPPER_BLOCK -> Material.EXPOSED_COPPER;
            case EXPOSED_COPPER -> Material.WEATHERED_COPPER;
            case WEATHERED_COPPER -> Material.OXIDIZED_COPPER;
            default -> null;
        };
        if (next == null || !ClaimProtection.canPlayerBuild(plugin, event.getPlayer(), clicked.getLocation(), next)) return;
        event.setCancelled(true);
        ItemStack oxidized = held.clone();
        oxidized.setType(next);
        oxidized.setAmount(1);
        held.setAmount(held.getAmount() - 1);
        var overflow = event.getPlayer().getInventory().addItem(oxidized);
        overflow.values().forEach(item -> event.getPlayer().getWorld().dropItemNaturally(event.getPlayer().getLocation(), item));
        levelled.setLevel(levelled.getLevel() - 1);
        if (levelled.getLevel() <= 0) clicked.setType(Material.CAULDRON, false);
        else clicked.setBlockData(levelled, false);
        clicked.getWorld().playSound(clicked.getLocation(), org.bukkit.Sound.BLOCK_COPPER_BULB_TURN_ON, .8f, 1.2f);
    }
}
