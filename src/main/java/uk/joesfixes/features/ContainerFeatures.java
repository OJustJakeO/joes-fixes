package uk.joesfixes.features;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Barrel;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.CookingRecipe;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;

public final class ContainerFeatures implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey barrelContentsKey;

    public ContainerFeatures(JavaPlugin plugin) {
        this.plugin = plugin;
        barrelContentsKey = new NamespacedKey(plugin, "barrel_inventory_54");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void openLargeBarrel(PlayerInteractEvent event) {
        if (!plugin.getConfig().getBoolean("features.enlarged-barrels", true)) return;
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.BARREL || !(block.getState() instanceof Barrel barrel)) return;
        event.setCancelled(true);
        LargeBarrelHolder holder = new LargeBarrelHolder(block);
        Inventory inventory = Bukkit.createInventory(holder, 54, Component.text(barrel.getCustomName() == null ? "Large Barrel" : barrel.getCustomName()));
        holder.setInventory(inventory);
        loadBarrel(barrel, inventory);
        event.getPlayer().openInventory(inventory);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void saveLargeBarrel(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof LargeBarrelHolder holder)) return;
        if (!(holder.getBlock().getState() instanceof Barrel barrel)) return;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (org.bukkit.util.io.BukkitObjectOutputStream out = new org.bukkit.util.io.BukkitObjectOutputStream(bytes)) {
                out.writeObject(event.getInventory().getContents());
            }
            barrel.getPersistentDataContainer().set(barrelContentsKey, PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
            barrel.getInventory().clear();
            barrel.update(true, false);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save 54-slot barrel inventory: " + ex.getMessage());
        }
    }

    private void loadBarrel(Barrel barrel, Inventory inventory) {
        byte[] bytes = barrel.getPersistentDataContainer().get(barrelContentsKey, PersistentDataType.BYTE_ARRAY);
        if (bytes != null) {
            try (org.bukkit.util.io.BukkitObjectInputStream in = new org.bukkit.util.io.BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
                Object data = in.readObject();
                if (data instanceof ItemStack[] contents && contents.length == inventory.getSize()) inventory.setContents(contents);
            } catch (IOException | ClassNotFoundException ex) {
                plugin.getLogger().warning("Could not load 54-slot barrel inventory: " + ex.getMessage());
            }
            var overflow = inventory.addItem(barrel.getInventory().getContents());
            overflow.values().forEach(item -> barrel.getWorld().dropItemNaturally(barrel.getLocation(), item));
        } else {
            ItemStack[] original = barrel.getInventory().getContents();
            ItemStack[] expanded = new ItemStack[54];
            System.arraycopy(original, 0, expanded, 0, Math.min(original.length, 27));
            inventory.setContents(expanded);
        }
        barrel.getInventory().clear();
        barrel.update(true, false);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void furnaceItemFilterClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory() instanceof FurnaceInventory furnace) scheduleFurnaceFilter(furnace);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void furnaceItemFilterHopper(InventoryMoveItemEvent event) {
        if (event.getDestination() instanceof FurnaceInventory furnace) scheduleFurnaceFilter(furnace);
    }

    private void scheduleFurnaceFilter(FurnaceInventory furnace) {
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack input = furnace.getSmelting();
            if (input == null || input.getType().isAir() || hasCookingRecipe(input)) return;
            ItemStack output = furnace.getResult();
            if (output != null && !output.getType().isAir() && !output.isSimilar(input)) return;
            int max = input.getMaxStackSize();
            int current = output == null || output.getType().isAir() ? 0 : output.getAmount();
            int move = Math.min(input.getAmount(), max - current);
            if (move <= 0) return;
            ItemStack moved = input.clone();
            moved.setAmount(current + move);
            furnace.setResult(moved);
            if (move == input.getAmount()) furnace.setSmelting(null);
            else {
                input.setAmount(input.getAmount() - move);
                furnace.setSmelting(input);
            }
        });
    }

    private boolean hasCookingRecipe(ItemStack input) {
        Iterator<org.bukkit.inventory.Recipe> iterator = Bukkit.recipeIterator();
        while (iterator.hasNext()) {
            org.bukkit.inventory.Recipe recipe = iterator.next();
            if (recipe instanceof CookingRecipe<?> cooking && cooking.getInputChoice().test(input)) return true;
        }
        return false;
    }

    private static final class LargeBarrelHolder implements InventoryHolder {
        private final Block block;
        private Inventory inventory;
        private LargeBarrelHolder(Block block) { this.block = block; }
        private Block getBlock() { return block; }
        private void setInventory(Inventory inventory) { this.inventory = inventory; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
