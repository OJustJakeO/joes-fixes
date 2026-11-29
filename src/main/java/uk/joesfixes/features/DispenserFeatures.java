package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Campfire;
import org.bukkit.block.Dispenser;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Levelled;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Iterator;

public final class DispenserFeatures implements Listener {
    private final JavaPlugin plugin;
    public DispenserFeatures(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void dispenserCustomInteractions(BlockDispenseEvent event) {
        if (!(event.getBlock().getState() instanceof Dispenser dispenser)) return;
        Block target = event.getBlock();
        if (event.getBlock().getBlockData() instanceof Directional directional) target = target.getRelative(directional.getFacing());
        ItemStack item = event.getItem();
        Material type = item.getType();

        if (target.getState() instanceof Campfire campfire) {
            ItemStack cooked = cookingResult(item);
            if (cooked == null) return;
            int slot = firstEmptyCampfireSlot(campfire);
            if (slot < 0) return;
            event.setCancelled(true);
            removeOne(dispenser, type);
            campfire.getInventory().setItem(slot, item.clone());
            campfire.setCookTime(slot, 0);
            campfire.setCookTimeTotal(slot, 100);
            campfire.update(true, false);
            return;
        }

        if (type == Material.WATER_BUCKET || type == Material.LAVA_BUCKET || type == Material.BUCKET) {
            if (handleCauldron(event, dispenser, target, type)) return;
        }

        if (type == Material.PUMPKIN && target.getType().isAir() && target.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid()) {
            event.setCancelled(true);
            removeOne(dispenser, type);
            target.setType(Material.PUMPKIN, true);
            if (target.getBlockData() instanceof Directional directional) directional.setFacing(dispenser.getBlockData() instanceof Directional d ? d.getFacing() : org.bukkit.block.BlockFace.NORTH);
            return;
        }

        if (type == Material.SHEARS && target.getType() == Material.PUMPKIN) {
            event.setCancelled(true);
            removeOne(dispenser, type);
            target.setType(Material.CARVED_PUMPKIN, true);
            target.getWorld().dropItemNaturally(target.getLocation(), new ItemStack(Material.PUMPKIN_SEEDS, 4));
        }
    }

    private boolean handleCauldron(BlockDispenseEvent event, Dispenser dispenser, Block target, Material item) {
        Material block = target.getType();
        if (item == Material.WATER_BUCKET && (block == Material.CAULDRON || block == Material.WATER_CAULDRON)) {
            event.setCancelled(true);
            removeOne(dispenser, item);
            addItem(dispenser, new ItemStack(Material.BUCKET));
            if (block == Material.CAULDRON) target.setType(Material.WATER_CAULDRON, false);
            Levelled data = (Levelled) target.getBlockData();
            data.setLevel(Math.min(data.getMaximumLevel(), data.getLevel() + 1));
            target.setBlockData(data, false);
            return true;
        }
        if (item == Material.LAVA_BUCKET && block == Material.CAULDRON) {
            event.setCancelled(true);
            removeOne(dispenser, item);
            addItem(dispenser, new ItemStack(Material.BUCKET));
            target.setType(Material.LAVA_CAULDRON, false);
            return true;
        }
        if (item == Material.BUCKET && block == Material.WATER_CAULDRON) {
            Levelled data = (Levelled) target.getBlockData();
            if (data.getLevel() < data.getMaximumLevel()) return false;
            event.setCancelled(true);
            removeOne(dispenser, item);
            addItem(dispenser, new ItemStack(Material.WATER_BUCKET));
            data.setLevel(data.getLevel() - 1);
            if (data.getLevel() <= 0) target.setType(Material.CAULDRON, false);
            else target.setBlockData(data, false);
            return true;
        }
        if (item == Material.BUCKET && block == Material.LAVA_CAULDRON) {
            event.setCancelled(true);
            removeOne(dispenser, item);
            addItem(dispenser, new ItemStack(Material.LAVA_BUCKET));
            target.setType(Material.CAULDRON, false);
            return true;
        }
        return false;
    }

    private ItemStack cookingResult(ItemStack input) {
        Iterator<org.bukkit.inventory.Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            org.bukkit.inventory.Recipe recipe = iterator.next();
            if (recipe instanceof CookingRecipe<?> cooking && cooking.getInputChoice().test(input)) return cooking.getResult().clone();
        }
        return null;
    }

    private int firstEmptyCampfireSlot(Campfire campfire) {
        for (int slot = 0; slot < campfire.getInventory().getSize(); slot++) {
            ItemStack item = campfire.getInventory().getItem(slot);
            if (item == null || item.getType().isAir()) return slot;
        }
        return -1;
    }

    private void removeOne(Dispenser dispenser, Material type) {
        dispenser.getInventory().removeItem(new ItemStack(type, 1));
        dispenser.update(true, false);
    }

    private void addItem(Dispenser dispenser, ItemStack item) {
        var overflow = dispenser.getInventory().addItem(item);
        overflow.values().forEach(stack -> dispenser.getWorld().dropItemNaturally(dispenser.getLocation(), stack));
        dispenser.update(true, false);
    }
}
