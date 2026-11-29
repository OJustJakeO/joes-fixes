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
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public final class ContainerFeatures implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey barrelContentsKey;
    private final Map<String, LargeBarrelHolder> openBarrels = new HashMap<>();

    public ContainerFeatures(JavaPlugin plugin) {
        this.plugin = plugin;
        barrelContentsKey = new NamespacedKey(plugin, "barrel_inventory_54");
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::autosaveOpenBarrels, 100L, 100L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void openLargeBarrel(PlayerInteractEvent event) {
        if (!plugin.getConfig().getBoolean("features.enlarged-barrels", true)) return;
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || block.getType() != Material.BARREL || !(block.getState() instanceof Barrel barrel)) return;
        event.setCancelled(true);

        String key = key(block);
        LargeBarrelHolder holder = openBarrels.get(key);
        if (holder == null) {
            holder = new LargeBarrelHolder(block);
            Inventory inventory = Bukkit.createInventory(holder, 54,
                    Component.text(barrel.getCustomName() == null ? "Large Barrel" : barrel.getCustomName()));
            holder.setInventory(inventory);
            byte[] bytes = barrel.getPersistentDataContainer().get(barrelContentsKey, PersistentDataType.BYTE_ARRAY);
            if (bytes != null) {
                if (!deserialize(bytes, inventory)) {
                    plugin.getLogger().severe("Large barrel data could not be decoded at " + block.getLocation() + "; refusing to open it to prevent item loss.");
                    event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This barrel's saved data could not be read. Please contact an administrator; its contents were preserved.");
                    return;
                }
                if (hasItems(barrel.getInventory().getContents())) {
                    List<ItemStack> overflow = addNonEmpty(inventory, barrel.getInventory().getContents());
                    if (!overflow.isEmpty()) {
                        plugin.getLogger().severe("Barrel has both saved and native contents that do not fit; refusing to open at " + block.getLocation());
                        event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This barrel needs administrator recovery before opening.");
                        return;
                    }
                }
            } else {
                ItemStack[] original = barrel.getInventory().getContents();
                ItemStack[] expanded = new ItemStack[54];
                System.arraycopy(original, 0, expanded, 0, Math.min(original.length, 27));
                inventory.setContents(expanded);
            }
            if (!saveBarrel(holder)) {
                plugin.getLogger().severe("Could not persist large barrel before opening at " + block.getLocation());
                event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "The barrel could not be safely saved. Please try again.");
                return;
            }
            openBarrels.put(key, holder);
        }
        event.getPlayer().openInventory(holder.getInventory());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void saveLargeBarrelOnClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof LargeBarrelHolder holder)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!holder.getInventory().getViewers().isEmpty()) {
                saveBarrel(holder);
                return;
            }
            if (saveBarrel(holder)) openBarrels.remove(key(holder.getBlock()), holder);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventBreakingOpenLargeBarrel(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.BARREL) return;
        LargeBarrelHolder holder = openBarrels.get(key(event.getBlock()));
        if (holder != null && !holder.getInventory().getViewers().isEmpty()) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "Close the large barrel before breaking it.");
            return;
        }
        if (event.getBlock().getState() instanceof Barrel barrel) {
            byte[] bytes = barrel.getPersistentDataContainer().get(barrelContentsKey, PersistentDataType.BYTE_ARRAY);
            if (bytes != null) {
                Inventory decoded = Bukkit.createInventory(null, 54);
                if (!deserialize(bytes, decoded)) {
                    event.setCancelled(true);
                    event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This barrel's saved data is unreadable; breaking it is blocked to prevent item loss.");
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void dropLargeBarrelContentsOnBreak(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.BARREL || !(event.getBlock().getState() instanceof Barrel barrel)) return;
        String key = key(event.getBlock());
        LargeBarrelHolder holder = openBarrels.get(key);
        byte[] bytes = barrel.getPersistentDataContainer().get(barrelContentsKey, PersistentDataType.BYTE_ARRAY);
        if (holder == null && bytes == null) return;

        Inventory contents = Bukkit.createInventory(null, 54);
        if (holder != null) contents.setContents(holder.getInventory().getContents().clone());
        else if (!deserialize(bytes, contents)) return;
        List<ItemStack> overflowItems = addNonEmpty(contents, barrel.getInventory().getContents());

        event.setDropItems(false);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.getBlock().getType() != Material.AIR) return;
            event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), new ItemStack(Material.BARREL));
            for (ItemStack item : contents.getContents()) {
                if (item != null && !item.getType().isAir()) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), item);
            }
            for (ItemStack item : overflowItems) event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), item);
            openBarrels.remove(key);
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectLargeBarrelsFromEntityExplosions(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isCustomBarrel);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectLargeBarrelsFromBlockExplosions(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isCustomBarrel);
    }

    private boolean isCustomBarrel(Block block) {
        if (block.getType() != Material.BARREL) return false;
        if (openBarrels.containsKey(key(block))) return true;
        return block.getState() instanceof Barrel barrel
                && barrel.getPersistentDataContainer().has(barrelContentsKey, PersistentDataType.BYTE_ARRAY);
    }

    public void saveAll() { autosaveOpenBarrels(); }

    private void autosaveOpenBarrels() {
        for (LargeBarrelHolder holder : openBarrels.values()) saveBarrel(holder);
    }

    private boolean saveBarrel(LargeBarrelHolder holder) {
        if (holder.getBlock().getType() != Material.BARREL || !(holder.getBlock().getState() instanceof Barrel barrel)) return false;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (org.bukkit.util.io.BukkitObjectOutputStream out = new org.bukkit.util.io.BukkitObjectOutputStream(bytes)) {
                out.writeObject(holder.getInventory().getContents());
            }
            barrel.getPersistentDataContainer().set(barrelContentsKey, PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
            barrel.getInventory().clear();
            return barrel.update(true, false);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save 54-slot barrel inventory at " + holder.getBlock().getLocation() + ": " + ex.getMessage());
            return false;
        }
    }

    private boolean deserialize(byte[] bytes, Inventory inventory) {
        try (org.bukkit.util.io.BukkitObjectInputStream in = new org.bukkit.util.io.BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            Object data = in.readObject();
            if (!(data instanceof ItemStack[] contents) || contents.length != 54) return false;
            inventory.setContents(contents);
            return true;
        } catch (IOException | ClassNotFoundException | RuntimeException ex) {
            plugin.getLogger().warning("Could not decode 54-slot barrel data: " + ex.getMessage());
            return false;
        }
    }

    private List<ItemStack> addNonEmpty(Inventory inventory, ItemStack[] contents) {
        List<ItemStack> overflow = new java.util.ArrayList<>();
        for (ItemStack item : contents) {
            if (item == null || item.getType().isAir()) continue;
            overflow.addAll(inventory.addItem(item.clone()).values());
        }
        return overflow;
    }

    private boolean hasItems(ItemStack[] contents) {
        for (ItemStack item : contents) if (item != null && !item.getType().isAir()) return true;
        return false;
    }

    private String key(Block block) {
        return block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventHopperInterferenceWithOpenBarrels(InventoryMoveItemEvent event) {
        if (!plugin.getConfig().getBoolean("features.enlarged-barrels", true)) return;
        if (isOpenBarrelInventory(event.getSource()) || isOpenBarrelInventory(event.getDestination())) event.setCancelled(true);
    }

    private boolean isOpenBarrelInventory(Inventory inventory) {
        if (!(inventory.getHolder() instanceof Barrel barrel)) return false;
        return openBarrels.containsKey(key(barrel.getBlock()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void furnaceItemFilterClick(InventoryClickEvent event) {
        if (!plugin.getConfig().getBoolean("features.furnace-item-filter", true)) return;
        if (event.getView().getTopInventory() instanceof FurnaceInventory furnace) scheduleFurnaceFilter(furnace);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void furnaceItemFilterHopper(InventoryMoveItemEvent event) {
        if (!plugin.getConfig().getBoolean("features.furnace-item-filter", true)) return;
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
