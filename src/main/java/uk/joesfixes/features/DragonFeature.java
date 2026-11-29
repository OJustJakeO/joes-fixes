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

        if (plugin.getConfig().getBoolean("features.dragon-drops", true)) {
            event.getDrops().removeIf(item -> item.getType() == Material.DRAGON_EGG
                    || item.getType() == Material.ELYTRA || item.getType() == Material.DRAGON_HEAD
                    || item.getType() == Material.DRAGON_BREATH);

            double elytra = Math.max(0.0, plugin.getConfig().getDouble("dragon.drops.elytra", 30.0));
            double head = Math.max(0.0, plugin.getConfig().getDouble("dragon.drops.dragon-head", 30.0));
            double breath = Math.max(0.0, plugin.getConfig().getDouble("dragon.drops.dragon-breath", 40.0));
            double total = elytra + head + breath;
            if (total > 0.0) {
                double roll = ThreadLocalRandom.current().nextDouble(total);
                Material reward = roll < elytra ? Material.ELYTRA
                        : roll < elytra + head ? Material.DRAGON_HEAD : Material.DRAGON_BREATH;
                event.getDrops().add(new ItemStack(reward));
            }

            double extraEggChance = Math.max(0.0, Math.min(100.0, plugin.getConfig().getDouble("dragon.extra-egg-chance", 0.1)));
            if (ThreadLocalRandom.current().nextDouble(100.0) < extraEggChance)
                event.getDrops().add(new ItemStack(Material.DRAGON_EGG));
        }

        if (!plugin.getConfig().getBoolean("features.dragon-monthly-egg", true)) return;
        String thisMonth = YearMonth.now().toString();
        String lastMonth = plugin.getConfig().getString("dragon.last-monthly-egg", "");
        if (thisMonth.equals(lastMonth)) return;

        Player killer = event.getEntity().getKiller();
        if (killer != null) {
            var overflow = killer.getInventory().addItem(new ItemStack(Material.DRAGON_EGG));
            overflow.values().forEach(item -> killer.getWorld().dropItemNaturally(killer.getLocation(), item));
        } else {
            event.getDrops().add(new ItemStack(Material.DRAGON_EGG));
        }
        plugin.getConfig().set("dragon.last-monthly-egg", thisMonth);
        plugin.saveConfig();
    }
}
