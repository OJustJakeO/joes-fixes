package uk.joesfixes.features;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.loot.LootContext;
import org.bukkit.loot.LootTable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class PerPlayerLootFeature implements Listener {
    private static final int MAX_READ_BYTES = 16 * 1024 * 1024;
    private final JavaPlugin plugin;
    private final Map<String, PlayerLootHolder> active = new HashMap<>();

    public PerPlayerLootFeature(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::autosave, 100L, 100L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void openPlayerLootChest(PlayerInteractEvent event) {
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || !(block.getState() instanceof Chest chest)) return;
        if (chest.getInventory().getSize() == 54) {
            if (hasLegacyDoubleChestData(block, chest)) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This double chest contains legacy personal-loot data. It is locked to prevent data loss; contact an administrator for recovery.");
            }
            return; // New double chests use vanilla handling.
        }
        if (chest.getInventory().getSize() != 27 || chest.getLootTable() == null) return;
        if (event.getPlayer().isSneaking()) return; // Preserve vanilla sneak-use and block placement.
        boolean featureEnabled = plugin.getConfig().getBoolean("features.per-player-loot", true)
                && plugin.getConfig().getBoolean("features.natural-loot-refill", true);
        if (!featureEnabled && !hasPersonalLootData(block, chest)) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        String activeKey = activeKey(block, player.getUniqueId());
        PlayerLootHolder holder = active.get(activeKey);
        List<ItemStack> overflowItems = new ArrayList<>();
        if (holder == null) {
            holder = new PlayerLootHolder(block, player.getUniqueId());
            Inventory inventory = Bukkit.createInventory(holder, 27,
                    Component.text(chest.getCustomName() == null ? "Loot Chest" : chest.getCustomName()));
            holder.setInventory(inventory);

            File dataFile = lootFile(block, player.getUniqueId());
            byte[] legacyPdc = chest.getPersistentDataContainer().get(playerKey(player.getUniqueId()), PersistentDataType.BYTE_ARRAY);
            boolean savedExists = dataFile.exists() || legacyPdc != null;
            boolean loaded;
            if (dataFile.exists()) {
                loaded = loadFile(dataFile, inventory);
            } else if (legacyPdc != null) {
                loaded = load(legacyPdc, inventory);
            } else {
                overflowItems = generate(chest, player, inventory);
                loaded = true;
            }
            if (!loaded) {
                plugin.getLogger().severe("Personal loot data could not be decoded at " + block.getLocation() + " for " + player.getUniqueId());
                player.sendMessage(org.bukkit.ChatColor.RED + "This chest's saved loot could not be read. Its data has been preserved; contact an administrator.");
                return;
            }
            if (!save(holder)) {
                player.sendMessage(org.bukkit.ChatColor.RED + "This chest's loot could not be safely saved. Please try again.");
                return;
            }
            active.put(activeKey, holder);
        }
        for (ItemStack overflow : overflowItems) {
            var leftover = player.getInventory().addItem(overflow);
            leftover.values().forEach(stack -> player.getWorld().dropItemNaturally(player.getLocation(), stack));
        }
        player.openInventory(holder.getInventory());
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventHopperAccessToPersonalLoot(InventoryMoveItemEvent event) {
        if (isPersonalLootInventory(event.getSource()) || isPersonalLootInventory(event.getDestination())) event.setCancelled(true);
    }

    private boolean hasPersonalLootData(Block block, Chest chest) {
        if (lootDirectory(block).exists()) return true;
        return chest.getPersistentDataContainer().getKeys().stream()
                .anyMatch(key -> key.getNamespace().equals(plugin.getName().toLowerCase(java.util.Locale.ROOT)) && key.getKey().startsWith("loot_"));
    }

    private boolean isPersonalLootInventory(Inventory inventory) {
        InventoryHolder holder = inventory.getHolder();
        if (holder instanceof Chest chest) {
            if (chest.getInventory().getSize() == 54) return hasLegacyDoubleChestData(chest.getBlock(), chest);
            if (chest.getInventory().getSize() != 27 || chest.getLootTable() == null) return false;
            boolean enabled = plugin.getConfig().getBoolean("features.per-player-loot", true)
                    && plugin.getConfig().getBoolean("features.natural-loot-refill", true);
            return enabled || hasPersonalLootData(chest.getBlock(), chest);
        }
        if (holder instanceof org.bukkit.block.DoubleChest doubleChest) {
            for (InventoryHolder side : new InventoryHolder[]{doubleChest.getLeftSide(), doubleChest.getRightSide()}) {
                if (side instanceof Chest sideChest && sideChest.getInventory().getSize() == 54
                        && hasLegacyDoubleChestData(sideChest.getBlock(), sideChest)) return true;
            }
            return false;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventBreakingChestWithOpenPersonalLoot(BlockBreakEvent event) {
        if (!(event.getBlock().getState() instanceof Chest chest)) return;
        if (chest.getInventory().getSize() == 54 && hasLegacyDoubleChestData(event.getBlock(), chest)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This double chest has legacy personal-loot data; breaking it is blocked to prevent loss.");
            return;
        }
        if (chest.getInventory().getSize() != 27 || chest.getLootTable() == null) return;
        if (hasUnreadablePersonalLoot(event.getBlock(), chest)) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This chest has unreadable personal-loot data; breaking it is blocked to prevent loss.");
            return;
        }
        String prefix = event.getBlock().getWorld().getUID() + ":" + event.getBlock().getX() + ":" + event.getBlock().getY() + ":" + event.getBlock().getZ() + ":";
        for (Map.Entry<String, PlayerLootHolder> entry : active.entrySet()) {
            if (!entry.getKey().startsWith(prefix)) continue;
            if (!entry.getValue().getInventory().getViewers().isEmpty()) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "Close the personal loot chest before breaking it.");
                return;
            }
            if (!save(entry.getValue())) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(org.bukkit.ChatColor.RED + "This personal loot chest could not be saved; breaking it is blocked to prevent item loss.");
                return;
            }
        }
    }

    private boolean hasUnreadablePersonalLoot(Block block, Chest chest) {
        File directory = lootDirectory(block);
        if (directory.exists()) {
            File[] files = directory.listFiles((dir, name) -> name.endsWith(".dat"));
            if (files == null) return true;
            for (File file : files) {
                Inventory test = Bukkit.createInventory(null, 27);
                if (!loadFile(file, test)) return true;
            }
        }
        for (NamespacedKey key : chest.getPersistentDataContainer().getKeys()) {
            if (!key.getNamespace().equals(plugin.getName().toLowerCase(java.util.Locale.ROOT)) || !key.getKey().startsWith("loot_")) continue;
            byte[] bytes = chest.getPersistentDataContainer().get(key, PersistentDataType.BYTE_ARRAY);
            Inventory test = Bukkit.createInventory(null, 27);
            if (bytes == null || !load(bytes, test)) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectPersonalLootFromFire(BlockBurnEvent event) {
        if (isPersonalLootChest(event.getBlock())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectPersonalLootFromEntityExplosions(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isPersonalLootChest);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectPersonalLootFromBlockExplosions(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isPersonalLootChest);
    }

    private boolean isPersonalLootChest(Block block) {
        if (!(block.getState() instanceof Chest chest)) return false;
        if (chest.getInventory().getSize() == 54) return hasLegacyDoubleChestData(block, chest);
        if (chest.getLootTable() == null || chest.getInventory().getSize() != 27) return false;
        String prefix = block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ() + ":";
        if (active.keySet().stream().anyMatch(key -> key.startsWith(prefix)) || lootDirectory(block).exists()) return true;
        return hasLegacyPdcLoot(chest);
    }

    private boolean hasLegacyDoubleChestData(Block block, Chest chest) {
        if (hasPersonalLootData(block, chest)) return true;
        for (org.bukkit.block.BlockFace face : new org.bukkit.block.BlockFace[]{org.bukkit.block.BlockFace.NORTH, org.bukkit.block.BlockFace.SOUTH, org.bukkit.block.BlockFace.EAST, org.bukkit.block.BlockFace.WEST}) {
            Block adjacent = block.getRelative(face);
            if (adjacent.getType() != Material.CHEST || !(adjacent.getState() instanceof Chest other)) continue;
            if (other.getInventory().getSize() == 54 && hasPersonalLootData(adjacent, other)) return true;
        }
        return false;
    }

    private boolean hasLegacyPdcLoot(Chest chest) {
        return chest.getPersistentDataContainer().getKeys().stream()
                .anyMatch(key -> key.getNamespace().equals(plugin.getName().toLowerCase(java.util.Locale.ROOT)) && key.getKey().startsWith("loot_"));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void cleanupPersonalLootOnBreak(BlockBreakEvent event) {
        if (!(event.getBlock().getState() instanceof Chest chest) || chest.getLootTable() == null || chest.getInventory().getSize() != 27) return;
        File directory = lootDirectory(event.getBlock());
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (event.getBlock().getType() != Material.CHEST) deleteLootDirectory(directory);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void savePlayerLootOnClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PlayerLootHolder holder)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            boolean saved = save(holder);
            if (saved && holder.getInventory().getViewers().isEmpty()) active.remove(activeKey(holder.block(), holder.playerId()), holder);
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void saveAfterClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PlayerLootHolder holder)
            plugin.getServer().getScheduler().runTask(plugin, () -> save(holder));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void saveAfterDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof PlayerLootHolder holder)
            plugin.getServer().getScheduler().runTask(plugin, () -> save(holder));
    }

    public void saveAll() { autosave(); }

    private void autosave() {
        for (PlayerLootHolder holder : active.values()) save(holder);
    }

    private boolean save(PlayerLootHolder holder) {
        if (!(holder.block().getState() instanceof Chest chest)) return false;
        byte[] bytes;
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (org.bukkit.util.io.BukkitObjectOutputStream out = new org.bukkit.util.io.BukkitObjectOutputStream(buffer)) {
                out.writeObject(holder.getInventory().getContents());
            }
            bytes = buffer.toByteArray();
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not serialize personal loot at " + holder.block().getLocation() + ": " + ex.getMessage());
            return false;
        }

        File file = lootFile(holder.block(), holder.playerId());
        try {
            writeAtomic(file, bytes);
            // Remove the old chunk-PDC entry only after the external save succeeds.
            chest.getPersistentDataContainer().remove(playerKey(holder.playerId()));
            chest.update(true, false);
            return true;
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not write personal loot file at " + holder.block().getLocation() + ": " + ex.getMessage());
            if (bytes.length > 1024 * 1024) return false; // Do not put very large item data back into chunk NBT.
            chest.getPersistentDataContainer().set(playerKey(holder.playerId()), PersistentDataType.BYTE_ARRAY, bytes);
            return chest.update(true, false);
        }
    }

    private void writeAtomic(File file, byte[] bytes) throws IOException {
        File parent = file.getParentFile();
        if (!parent.exists() && !parent.mkdirs() && !parent.isDirectory()) throw new IOException("Could not create " + parent);
        File temp = new File(parent, file.getName() + ".tmp");
        try {
            Files.write(temp.toPath(), bytes);
            try {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp.toPath());
        }
    }

    private void deleteLootDirectory(File directory) {
        if (!directory.exists()) return;
        File[] files = directory.listFiles();
        if (files != null) for (File file : files) {
            if (file.isDirectory()) deleteLootDirectory(file);
            else if (!file.delete()) plugin.getLogger().warning("Could not remove personal loot file " + file);
        }
        if (!directory.delete()) plugin.getLogger().warning("Could not remove personal loot directory " + directory);
    }

    private List<ItemStack> generate(Chest chest, Player player, Inventory inventory) {
        LootTable table = chest.getLootTable();
        if (table == null) return List.of();
        long seed = chest.getSeed() ^ player.getUniqueId().getMostSignificantBits()
                ^ player.getUniqueId().getLeastSignificantBits() ^ System.nanoTime();
        LootContext context = new LootContext.Builder(chest.getLocation()).killer(player).build();
        Collection<ItemStack> loot = table.populateLoot(new Random(seed), context);
        var overflow = inventory.addItem(loot.toArray(new ItemStack[0]));
        return new ArrayList<>(overflow.values());
    }

    private boolean loadFile(File file, Inventory inventory) {
        try {
            long length = file.length();
            if (length < 1 || length > MAX_READ_BYTES) return false;
            return load(Files.readAllBytes(file.toPath()), inventory);
        } catch (IOException ex) {
            plugin.getLogger().warning("Could not read personal loot file " + file + ": " + ex.getMessage());
            return false;
        }
    }

    private boolean load(byte[] bytes, Inventory inventory) {
        if (bytes.length > MAX_READ_BYTES) return false;
        try (org.bukkit.util.io.BukkitObjectInputStream in = new org.bukkit.util.io.BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            Object data = in.readObject();
            if (!(data instanceof ItemStack[] contents) || contents.length != inventory.getSize()) return false;
            inventory.setContents(contents);
            return true;
        } catch (IOException | ClassNotFoundException | RuntimeException ex) {
            plugin.getLogger().warning("Could not load per-player chest contents: " + ex.getMessage());
            return false;
        }
    }

    private File lootDirectory(Block block) {
        return new File(new File(plugin.getDataFolder(), "personal-loot"), block.getWorld().getUID().toString()
                + File.separator + block.getX() + "_" + block.getY() + "_" + block.getZ());
    }

    private File lootFile(Block block, UUID playerId) {
        return new File(lootDirectory(block), playerId.toString() + ".dat");
    }

    private NamespacedKey playerKey(UUID playerId) {
        return new NamespacedKey(plugin, "loot_" + playerId.toString().replace("-", ""));
    }

    private String activeKey(Block block, UUID playerId) {
        return block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ() + ":" + playerId;
    }

    private static final class PlayerLootHolder implements InventoryHolder {
        private final Block block;
        private final UUID playerId;
        private Inventory inventory;
        private PlayerLootHolder(Block block, UUID playerId) { this.block = block; this.playerId = playerId; }
        private Block block() { return block; }
        private UUID playerId() { return playerId; }
        private void setInventory(Inventory inventory) { this.inventory = inventory; }
        @Override public Inventory getInventory() { return inventory; }
    }
}
