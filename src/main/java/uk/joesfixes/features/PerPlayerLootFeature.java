package uk.joesfixes.features;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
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
import java.io.IOException;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public final class PerPlayerLootFeature implements Listener {
    private final JavaPlugin plugin;
    private final Map<String, PlayerLootHolder> active = new HashMap<>();

    public PerPlayerLootFeature(JavaPlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getScheduler().runTaskTimer(plugin, this::autosave, 100L, 100L);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void openPlayerLootChest(PlayerInteractEvent event) {
        if (!plugin.getConfig().getBoolean("features.per-player-loot", true)
                || !plugin.getConfig().getBoolean("features.natural-loot-refill", true)) return;
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || !(block.getState() instanceof Chest chest) || chest.getLootTable() == null) return;
        if (chest.getInventory().getSize() != 27) return; // Keep double chests on vanilla handling; one PDC cannot safely represent both halves.
        event.setCancelled(true);
        Player player = event.getPlayer();
        String activeKey = activeKey(block, player.getUniqueId());
        PlayerLootHolder holder = active.get(activeKey);
        List<ItemStack> overflowItems = new ArrayList<>();
        if (holder == null) {
            holder = new PlayerLootHolder(block, player.getUniqueId());
            Inventory inventory = Bukkit.createInventory(holder, chest.getInventory().getSize(),
                    Component.text(chest.getCustomName() == null ? "Loot Chest" : chest.getCustomName()));
            holder.setInventory(inventory);
            byte[] saved = chest.getPersistentDataContainer().get(playerKey(player.getUniqueId()), PersistentDataType.BYTE_ARRAY);
            if (saved != null) {
                if (!load(saved, inventory)) {
                    plugin.getLogger().severe("Per-player loot data could not be decoded at " + block.getLocation() + " for " + player.getUniqueId());
                    player.sendMessage(org.bukkit.ChatColor.RED + "This chest's saved loot could not be read. Its data has been preserved; contact an administrator.");
                    return;
                }
            } else {
                overflowItems = generate(chest, player, inventory);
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
        if (!plugin.getConfig().getBoolean("features.per-player-loot", true)
                || !plugin.getConfig().getBoolean("features.natural-loot-refill", true)) return;
        if (isPersonalLootInventory(event.getSource()) || isPersonalLootInventory(event.getDestination())) event.setCancelled(true);
    }

    private boolean isPersonalLootInventory(Inventory inventory) {
        if (!(inventory.getHolder() instanceof Chest chest) || chest.getInventory().getSize() != 27) return false;
        return chest.getLootTable() != null;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventBreakingChestWithOpenPersonalLoot(BlockBreakEvent event) {
        if (!(event.getBlock().getState() instanceof Chest chest) || chest.getLootTable() == null) return;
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

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectPersonalLootFromEntityExplosions(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isPersonalLootChest);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void protectPersonalLootFromBlockExplosions(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isPersonalLootChest);
    }

    private boolean isPersonalLootChest(Block block) {
        if (!(block.getState() instanceof Chest chest) || chest.getLootTable() == null) return false;
        String prefix = block.getWorld().getUID() + ":" + block.getX() + ":" + block.getY() + ":" + block.getZ() + ":";
        if (active.keySet().stream().anyMatch(key -> key.startsWith(prefix))) return true;
        return chest.getPersistentDataContainer().getKeys().stream().anyMatch(key -> key.getNamespace().equals(plugin.getName().toLowerCase(java.util.Locale.ROOT)) && key.getKey().startsWith("loot_"));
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
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (org.bukkit.util.io.BukkitObjectOutputStream out = new org.bukkit.util.io.BukkitObjectOutputStream(bytes)) {
                out.writeObject(holder.getInventory().getContents());
            }
            chest.getPersistentDataContainer().set(playerKey(holder.playerId()), PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
            return chest.update(true, false);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save per-player chest contents at " + holder.block().getLocation() + ": " + ex.getMessage());
            return false;
        }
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

    private boolean load(byte[] bytes, Inventory inventory) {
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
