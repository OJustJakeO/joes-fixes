package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class GrindstoneFeature implements Listener {
    private final JavaPlugin plugin;
    public GrindstoneFeature(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void cleanContainerItemInGrindstone(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getType() != InventoryType.GRINDSTONE) return;
        Inventory top = event.getView().getTopInventory();
        if (event.getRawSlot() == 2) {
            int inputSlot = findCleanableInput(top);
            if (inputSlot < 0) return;
            ItemStack input = top.getItem(inputSlot);
            event.setCancelled(true);
            ItemStack clean = new ItemStack(input.getType(), 1);
            int amount = input.getAmount() - 1;
            if (amount <= 0) top.setItem(inputSlot, null);
            else { ItemStack remaining = input.clone(); remaining.setAmount(amount); top.setItem(inputSlot, remaining); }
            var overflow = event.getWhoClicked().getInventory().addItem(clean);
            overflow.values().forEach(item -> event.getWhoClicked().getWorld().dropItemNaturally(event.getWhoClicked().getLocation(), item));
            top.setItem(2, null);
            plugin.getServer().getScheduler().runTask(plugin, () -> updateResult(top));
            return;
        }
        if (event.getRawSlot() == 0 || event.getRawSlot() == 1) plugin.getServer().getScheduler().runTask(plugin, () -> updateResult(top));
    }

    private void updateResult(Inventory inventory) {
        int slot = findCleanableInput(inventory);
        if (slot < 0) { inventory.setItem(2, null); return; }
        ItemStack input = inventory.getItem(slot);
        inventory.setItem(2, new ItemStack(input.getType(), 1));
    }

    private int findCleanableInput(Inventory inventory) {
        for (int slot = 0; slot <= 1; slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item != null && isCleanable(item.getType())) return slot;
        }
        return -1;
    }

    private boolean isCleanable(Material material) {
        String name = material.name();
        return name.equals("SHULKER_BOX") || name.endsWith("_SHULKER_BOX")
                || name.equals("BEEHIVE") || name.equals("BEE_NEST");
    }
}
