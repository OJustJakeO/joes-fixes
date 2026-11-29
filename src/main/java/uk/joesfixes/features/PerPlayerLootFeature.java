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
import org.bukkit.event.inventory.InventoryCloseEvent;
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
import java.util.Random;

public final class PerPlayerLootFeature implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey lootPrefix;

    public PerPlayerLootFeature(JavaPlugin plugin) {
        this.plugin = plugin;
        lootPrefix = new NamespacedKey(plugin, "player_loot_");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void openPlayerLootChest(PlayerInteractEvent event) {
        if (!plugin.getConfig().getBoolean("features.per-player-loot", true)) return;
        if (event.getHand() != org.bukkit.inventory.EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        Block block = event.getClickedBlock();
        if (block == null || !(block.getState() instanceof Chest chest) || chest.getLootTable() == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        NamespacedKey playerKey = playerKey(player);
        Inventory inventory = Bukkit.createInventory(new PlayerLootHolder(block, player.getUniqueId()),
                chest.getInventory().getSize(), Component.text(chest.getCustomName() == null ? "Loot Chest" : chest.getCustomName()));
        byte[] saved = chest.getPersistentDataContainer().get(playerKey, PersistentDataType.BYTE_ARRAY);
        if (saved != null) load(saved, inventory);
        else generate(chest, player, inventory);
        player.openInventory(inventory);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void savePlayerLoot(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof PlayerLootHolder holder)) return;
        if (!(holder.block().getState() instanceof Chest chest)) return;
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (org.bukkit.util.io.BukkitObjectOutputStream out = new org.bukkit.util.io.BukkitObjectOutputStream(bytes)) {
                out.writeObject(event.getInventory().getContents());
            }
            chest.getPersistentDataContainer().set(playerKey(holder.playerId()), PersistentDataType.BYTE_ARRAY, bytes.toByteArray());
            chest.update(true, false);
        } catch (IOException ex) {
            plugin.getLogger().severe("Could not save per-player chest contents: " + ex.getMessage());
        }
    }

    private void generate(Chest chest, Player player, Inventory inventory) {
        LootTable table = chest.getLootTable();
        if (table == null) return;
        long seed = chest.getSeed();
        seed ^= player.getUniqueId().getMostSignificantBits();
        seed ^= player.getUniqueId().getLeastSignificantBits();
        seed ^= System.nanoTime();
        LootContext context = new LootContext.Builder(chest.getLocation()).luck(player.getLuck()).killer(player).build();
        Collection<ItemStack> loot = table.populateLoot(new Random(seed), context);
        inventory.addItem(loot.toArray(new ItemStack[0]));
    }

    private void load(byte[] bytes, Inventory inventory) {
        try (org.bukkit.util.io.BukkitObjectInputStream in = new org.bukkit.util.io.BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
            Object data = in.readObject();
            if (data instanceof ItemStack[] contents && contents.length == inventory.getSize()) inventory.setContents(contents);
        } catch (IOException | ClassNotFoundException ex) {
            plugin.getLogger().warning("Could not load per-player chest contents: " + ex.getMessage());
        }
    }

    private NamespacedKey playerKey(Player player) {
        return new NamespacedKey(plugin, "loot_" + player.getUniqueId().toString().replace("-", ""));
    }

    private record PlayerLootHolder(Block block, java.util.UUID playerId) implements InventoryHolder {
        @Override public Inventory getInventory() { return Bukkit.createInventory(this, 27); }
    }
}
