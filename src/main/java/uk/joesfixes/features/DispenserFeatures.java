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
import org.bukkit.inventory.CampfireRecipe;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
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
        // Dispensers have no reliable acting-player identity; do not let custom direct block edits bypass claims.
        if (ClaimProtection.isClaimed(plugin, target.getLocation())) return;

        if (target.getState() instanceof Campfire campfire) {
            if (cookingResult(item) == null) return;
            int slot = firstEmptyCampfireSlot(campfire);
            if (slot < 0) return;
            event.setCancelled(true);
            removeOne(dispenser, type);
            campfire.setItem(slot, item.clone());
            campfire.setCookTime(slot, 0);
            campfire.setCookTimeTotal(slot, 100);
            campfire.update(true, false);
            return;
        }

        if (type == Material.WATER_BUCKET || type == Material.LAVA_BUCKET || type == Material.BUCKET) {
            if (handleCauldron(dispenser, target, type, event)) return;
        }

        if (type == Material.PUMPKIN && target.getType().isAir() && target.getRelative(org.bukkit.block.BlockFace.DOWN).getType().isSolid()) {
            event.setCancelled(true);
            removeOne(dispenser, type);
            target.setType(Material.PUMPKIN, true);
            if (target.getBlockData() instanceof Directional pumpkinData && dispenser.getBlockData() instanceof Directional dispenserData) {
                pumpkinData.setFacing(dispenserData.getFacing());
                target.setBlockData(pumpkinData, true);
            }
            return;
        }

        if (type == Material.SHEARS && target.getType() == Material.PUMPKIN) {
            event.setCancelled(true);
            damageShears(dispenser);
            target.setType(Material.CARVED_PUMPKIN, true);
            target.getWorld().dropItemNaturally(target.getLocation(), new ItemStack(Material.PUMPKIN_SEEDS, 4));
        }
    }

    private boolean handleCauldron(Dispenser dispenser, Block target, Material item, BlockDispenseEvent event) {
        Material block = target.getType();
        if (item == Material.WATER_BUCKET && (block == Material.CAULDRON || block == Material.WATER_CAULDRON)) {
            event.setCancelled(true);
            removeOne(dispenser, item);
            addItem(dispenser, new ItemStack(Material.BUCKET));
            target.setType(Material.WATER_CAULDRON, false);
            Levelled data = (Levelled) target.getBlockData();
            data.setLevel(data.getMaximumLevel());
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
            if (recipe instanceof CampfireRecipe campfire && campfire.getInputChoice().test(input)) return campfire.getResult().clone();
        }
        return null;
    }

    private int firstEmptyCampfireSlot(Campfire campfire) {
        for (int slot = 0; slot < campfire.getSize(); slot++) {
            ItemStack item = campfire.getItem(slot);
            if (item == null || item.getType().isAir()) return slot;
        }
        return -1;
    }

    private void removeOne(Dispenser dispenser, Material type) {
        dispenser.getInventory().removeItem(new ItemStack(type, 1));
        dispenser.update(true, false);
    }

    private void damageShears(Dispenser dispenser) {
        for (int slot = 0; slot < dispenser.getInventory().getSize(); slot++) {
            ItemStack stack = dispenser.getInventory().getItem(slot);
            if (stack == null || stack.getType() != Material.SHEARS) continue;
            if (!(stack.getItemMeta() instanceof Damageable meta)) return;
            int damage = meta.getDamage() + 1;
            if (damage >= stack.getType().getMaxDurability()) dispenser.getInventory().setItem(slot, null);
            else { meta.setDamage(damage); stack.setItemMeta(meta); dispenser.getInventory().setItem(slot, stack); }
            dispenser.update(true, false);
            return;
        }
    }

    private void addItem(Dispenser dispenser, ItemStack item) {
        var overflow = dispenser.getInventory().addItem(item);
        overflow.values().forEach(stack -> dispenser.getWorld().dropItemNaturally(dispenser.getLocation(), stack));
        dispenser.update(true, false);
    }
}
