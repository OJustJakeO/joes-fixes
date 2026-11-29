package uk.joesfixes.features;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.Villager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.MerchantRecipe;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.MapMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MiscFeatures implements Listener {
    private final JavaPlugin plugin;
    public MiscFeatures(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void emptyMapPaperDuplication(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getType() != InventoryType.CARTOGRAPHY || event.getRawSlot() != 2) return;
        Inventory top = event.getView().getTopInventory();
        ItemStack map = top.getItem(0);
        ItemStack paper = top.getItem(1);
        if (map == null || map.getType() != Material.MAP || paper == null || paper.getType() != Material.PAPER) return;
        if (map.getItemMeta() instanceof MapMeta mapMeta && mapMeta.getMapView() != null) return;
        event.setCancelled(true);
        int mapAmount = map.getAmount() - 1;
        int paperAmount = paper.getAmount() - 1;
        top.setItem(0, mapAmount <= 0 ? null : withAmount(map, mapAmount));
        top.setItem(1, paperAmount <= 0 ? null : withAmount(paper, paperAmount));
        var overflow = event.getWhoClicked().getInventory().addItem(new ItemStack(Material.MAP, 2));
        overflow.values().forEach(item -> event.getWhoClicked().getWorld().dropItemNaturally(event.getWhoClicked().getLocation(), item));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void addCustomVillagerTrades(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Villager villager)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!villager.isValid()) return;
            List<MerchantRecipe> recipes = new ArrayList<>(villager.getRecipes());
            if (villager.getProfession() == Villager.Profession.LIBRARIAN && !hasSwiftSneakBook(recipes)) {
                ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
                EnchantmentStorageMeta meta = (EnchantmentStorageMeta) book.getItemMeta();
                meta.addStoredEnchant(Enchantment.SWIFT_SNEAK, 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(3), true);
                book.setItemMeta(meta);
                MerchantRecipe recipe = new MerchantRecipe(book, 4);
                recipe.addIngredient(new ItemStack(Material.EMERALD, 24));
                recipe.addIngredient(new ItemStack(Material.BOOK));
                recipes.add(recipe);
            }
            if (villager.getProfession() == Villager.Profession.FISHERMAN && !hasSalmonBucketTrade(recipes)) {
                MerchantRecipe recipe = new MerchantRecipe(new ItemStack(Material.SALMON_BUCKET), 6);
                recipe.addIngredient(new ItemStack(Material.EMERALD, 3));
                recipe.addIngredient(new ItemStack(Material.BUCKET));
                recipes.add(recipe);
            }
            villager.setRecipes(recipes);
        });
    }

    private ItemStack withAmount(ItemStack source, int amount) {
        ItemStack copy = source.clone();
        copy.setAmount(amount);
        return copy;
    }

    private boolean hasSwiftSneakBook(List<MerchantRecipe> recipes) {
        for (MerchantRecipe recipe : recipes) {
            ItemStack result = recipe.getResult();
            if (result.getType() != Material.ENCHANTED_BOOK || !(result.getItemMeta() instanceof EnchantmentStorageMeta meta)) continue;
            if (meta.hasStoredEnchant(Enchantment.SWIFT_SNEAK)) return true;
        }
        return false;
    }

    private boolean hasSalmonBucketTrade(List<MerchantRecipe> recipes) {
        return recipes.stream().anyMatch(recipe -> recipe.getResult().getType() == Material.SALMON_BUCKET);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void unclaimLongOfflinePets(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof Tameable tameable) || tameable.getOwner() == null) return;
        org.bukkit.entity.EntityType type = tameable.getType();
        if (type != org.bukkit.entity.EntityType.WOLF && type != org.bukkit.entity.EntityType.CAT
                && type != org.bukkit.entity.EntityType.PARROT && type != org.bukkit.entity.EntityType.HORSE) return;
        ItemStack held = event.getHand() == org.bukkit.inventory.EquipmentSlot.HAND
                ? event.getPlayer().getInventory().getItemInMainHand()
                : event.getPlayer().getInventory().getItemInOffHand();
        if (held.getType() != Material.LEAD) return;
        UUID ownerId = tameable.getOwner().getUniqueId();
        if (ownerId.equals(event.getPlayer().getUniqueId())) return;
        long lastSeen = Bukkit.getOfflinePlayer(ownerId).getLastSeen();
        if (lastSeen <= 0L || System.currentTimeMillis() - lastSeen < plugin.getConfig().getLong("limits.pet-unclaim-days", 60L) * 86_400_000L) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (!tameable.isValid() || tameable.getOwner() == null || !ownerId.equals(tameable.getOwner().getUniqueId())) return;
            tameable.setOwner(null);
            event.getPlayer().sendMessage(org.bukkit.ChatColor.GREEN + "This pet has been unclaimed because its owner has been inactive for 60+ days.");
        });
    }
}
