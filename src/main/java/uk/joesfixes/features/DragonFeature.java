package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.YearMonth;
import java.util.concurrent.ThreadLocalRandom;

public final class DragonFeature implements Listener {
    private final JavaPlugin plugin;
    public DragonFeature(JavaPlugin plugin) { this.plugin = plugin; }

    @EventHandler(priority = EventPriority.HIGH)
    public void customDragonDrops(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon)) return;
        event.getDrops().removeIf(item -> item.getType() == Material.DRAGON_EGG
                || item.getType() == Material.ELYTRA || item.getType() == Material.DRAGON_HEAD
                || item.getType() == Material.DRAGON_BREATH);

        double roll = ThreadLocalRandom.current().nextDouble() * 100.0;
        Material reward = roll < 30.0 ? Material.ELYTRA : roll < 60.0 ? Material.DRAGON_HEAD : Material.DRAGON_BREATH;
        event.getDrops().add(new ItemStack(reward));

        if (ThreadLocalRandom.current().nextDouble() < 0.001) event.getDrops().add(new ItemStack(Material.DRAGON_EGG));

        String thisMonth = YearMonth.now().toString();
        String lastMonth = plugin.getConfig().getString("dragon.last-monthly-egg", "");
        if (!thisMonth.equals(lastMonth)) {
            plugin.getConfig().set("dragon.last-monthly-egg", thisMonth);
            plugin.saveConfig();
            Player killer = event.getEntity().getKiller();
            if (killer != null) {
                var overflow = killer.getInventory().addItem(new ItemStack(Material.DRAGON_EGG));
                overflow.values().forEach(item -> killer.getWorld().dropItemNaturally(killer.getLocation(), item));
            } else {
                event.getDrops().add(new ItemStack(Material.DRAGON_EGG));
            }
        }
    }
}
