package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.block.data.Levelled;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class CompostFeature implements Listener {
    private final Map<Material, Double> chances = new EnumMap<>(Material.class);

    public CompostFeature(JavaPlugin plugin) {
        chances.put(Material.LEATHER, .10); chances.put(Material.WOODEN_SHOVEL, .10);
        chances.put(Material.ROTTEN_FLESH, .15); chances.put(Material.SALMON, .15);
        chances.put(Material.COD, .15); chances.put(Material.PORKCHOP, .15);
        chances.put(Material.BEEF, .15); chances.put(Material.CHICKEN, .15);
        chances.put(Material.RABBIT, .15); chances.put(Material.MUTTON, .15);
        chances.put(Material.BAMBOO, .15); chances.put(Material.WOODEN_SWORD, .20);
        chances.put(Material.WOODEN_HOE, .20); chances.put(Material.WOODEN_PICKAXE, .30);
        chances.put(Material.WOODEN_AXE, .30); chances.put(Material.POISONOUS_POTATO, .35);
        chances.put(Material.LEATHER_BOOTS, .40); chances.put(Material.FLOWERING_AZALEA_LEAVES, .50);
        chances.put(Material.LEATHER_HELMET, .50); chances.put(Material.LEATHER_LEGGINGS, .70);
        chances.put(Material.LEATHER_CHESTPLATE, .80);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void customComposting(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (event.getClickedBlock() == null || event.getClickedBlock().getType() != Material.COMPOSTER) return;
        if (!(event.getClickedBlock().getBlockData() instanceof Levelled levelled)) return;
        ItemStack held = event.getItem();
        int level = levelled.getLevel();

        if ((held == null || held.getType().isAir()) && level == 8) {
            event.setCancelled(true);
            levelled.setLevel(0);
            event.getClickedBlock().setBlockData(levelled);
            event.getClickedBlock().getWorld().dropItemNaturally(event.getClickedBlock().getLocation(), new ItemStack(Material.BONE_MEAL));
            event.getClickedBlock().getWorld().playSound(event.getClickedBlock().getLocation(), org.bukkit.Sound.BLOCK_COMPOSTER_EMPTY, 1f, 1f);
            return;
        }
        if (held == null || !chances.containsKey(held.getType()) || level >= 8) return;
        event.setCancelled(true);
        Material composted = held.getType();
        held.setAmount(held.getAmount() - 1);
        if (ThreadLocalRandom.current().nextDouble() < chances.get(composted)) {
            levelled.setLevel(level + 1);
            event.getClickedBlock().setBlockData(levelled);
            event.getClickedBlock().getWorld().playSound(event.getClickedBlock().getLocation(), org.bukkit.Sound.BLOCK_COMPOSTER_FILL, 1f, 1f);
        } else {
            event.getClickedBlock().getWorld().playSound(event.getClickedBlock().getLocation(), org.bukkit.Sound.BLOCK_COMPOSTER_EMPTY, 1f, 1f);
        }
    }
}
