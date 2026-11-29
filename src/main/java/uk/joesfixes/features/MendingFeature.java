package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class MendingFeature implements Listener {
    private final NamespacedKey toggleKey;
    public MendingFeature(JavaPlugin plugin) { toggleKey = new NamespacedKey(plugin, "sneak_click_mending"); }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void sneakClickRepair(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !event.getPlayer().isSneaking()) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getPlayer().getPersistentDataContainer().getOrDefault(toggleKey, PersistentDataType.BYTE, (byte) 1) == 0) return;
        ItemStack item = event.getPlayer().getInventory().getItemInMainHand();
        if (item.getType().isAir() || !item.containsEnchantment(Enchantment.MENDING) || !(item.getItemMeta() instanceof Damageable damageable)) return;
        int damage = damageable.getDamage();
        if (damage <= 0) return;
        int totalXp = Math.max(0, event.getPlayer().getTotalExperience());
        int xpCost = Math.min(totalXp, (damage + 1) / 2);
        if (xpCost <= 0) return;
        int repaired = Math.min(damage, xpCost * 2);
        damageable.setDamage(damage - repaired);
        item.setItemMeta(damageable);
        setTotalExperience(event.getPlayer(), totalXp - ((repaired + 1) / 2));
        event.setCancelled(true);
        event.getPlayer().sendMessage(org.bukkit.ChatColor.GREEN + "Mended " + repaired + " durability using " + ((repaired + 1) / 2) + " XP.");
        event.getPlayer().playSound(event.getPlayer().getLocation(), org.bukkit.Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .7f, 1.3f);
    }

    public NamespacedKey getToggleKey() { return toggleKey; }

    private void setTotalExperience(org.bukkit.entity.Player player, int total) {
        total = Math.max(0, total);
        int level = 0;
        while (level < 21863 && xpAtLevel(level + 1) <= total) level++;
        int within = total - xpAtLevel(level);
        int nextLevelCost = xpToNextLevel(level);
        player.setTotalExperience(total);
        player.setLevel(level);
        player.setExp(nextLevelCost <= 0 ? 0f : Math.max(0f, Math.min(.999f, (float) within / nextLevelCost)));
    }

    private int xpAtLevel(int level) {
        if (level <= 16) return level * level + 6 * level;
        if (level <= 31) return (int) (2.5 * level * level - 40.5 * level + 360);
        return (int) (4.5 * level * level - 162.5 * level + 2220);
    }

    private int xpToNextLevel(int level) {
        if (level <= 15) return 2 * level + 7;
        if (level <= 30) return 5 * level - 38;
        return 9 * level - 158;
    }
}
