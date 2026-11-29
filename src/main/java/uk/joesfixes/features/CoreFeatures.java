package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityTransformEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class CoreFeatures implements Listener {
    private final JavaPlugin plugin;
    private final NamespacedKey invisibleFrame;
    private final NamespacedKey lockedFrameRotation;
    private final NamespacedKey silencedByName;
    private final NamespacedKey originalSilent;
    private final NamespacedKey originalNameVisible;
    private final NamespacedKey originalWitherBarVisible;
    private final NamespacedKey babyLockByName;
    private final NamespacedKey originalBabyAgeLock;

    public CoreFeatures(JavaPlugin plugin) {
        this.plugin = plugin;
        invisibleFrame = new NamespacedKey(plugin, "frame_invisible");
        lockedFrameRotation = new NamespacedKey(plugin, "frame_rotation_locked");
        silencedByName = new NamespacedKey(plugin, "silenced_by_name");
        originalSilent = new NamespacedKey(plugin, "silenced_original_silent");
        originalNameVisible = new NamespacedKey(plugin, "silenced_original_name_visible");
        originalWitherBarVisible = new NamespacedKey(plugin, "silenced_original_wither_bar_visible");
        babyLockByName = new NamespacedKey(plugin, "baby_lock_by_name");
        originalBabyAgeLock = new NamespacedKey(plugin, "baby_original_age_lock");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void silkTouchGlowLichen(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.GLOW_LICHEN) return;
        if (!event.getPlayer().getInventory().getItemInMainHand().containsEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH)) return;
        event.setDropItems(false);
        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), new ItemStack(Material.GLOW_LICHEN));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void silkTouchVines(BlockBreakEvent event) {
        if (event.getBlock().getType() != Material.VINE) return;
        if (!event.getPlayer().getInventory().getItemInMainHand().containsEnchantment(org.bukkit.enchantments.Enchantment.SILK_TOUCH)) return;
        event.setDropItems(false);
        event.getBlock().getWorld().dropItemNaturally(event.getBlock().getLocation(), new ItemStack(Material.VINE));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void frameSpecialItems(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof org.bukkit.entity.ItemFrame frame)) return;
        ItemStack held = event.getHand() == EquipmentSlot.HAND ? event.getPlayer().getInventory().getItemInMainHand() : event.getPlayer().getInventory().getItemInOffHand();
        if (held.getType() == Material.DIAMOND) {
            event.setCancelled(true); toggleFrame(frame, invisibleFrame, true); consumeOne(held);
        } else if (held.getType() == Material.SLIME_BALL) {
            event.setCancelled(true); toggleFrame(frame, lockedFrameRotation, false); consumeOne(held);
        }
    }

    private void toggleFrame(org.bukkit.entity.ItemFrame frame, NamespacedKey key, boolean visibility) {
        var pdc = frame.getPersistentDataContainer();
        boolean enable = !pdc.has(key, PersistentDataType.BYTE);
        if (enable) pdc.set(key, PersistentDataType.BYTE, (byte) 1); else pdc.remove(key);
        if (visibility) frame.setVisible(!enable);
        frame.getWorld().playSound(frame.getLocation(), org.bukkit.Sound.BLOCK_AMETHYST_BLOCK_CHIME, 0.6f, enable ? 1.4f : 0.9f);
    }

    private void consumeOne(ItemStack item) {
        if (item.getAmount() <= 1) item.setAmount(0); else item.setAmount(item.getAmount() - 1);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventLockedFrameRotationEntity(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof org.bukkit.entity.ItemFrame frame)) return;
        if (frame.getPersistentDataContainer().has(lockedFrameRotation, PersistentDataType.BYTE)) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void preventLockedFrameRotation(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (clicked == null || !clicked.getType().name().contains("ITEM_FRAME")) return;
        for (Entity entity : clicked.getWorld().getNearbyEntities(clicked.getLocation().add(0.5, 0.5, 0.5), 0.8, 0.8, 0.8)) {
            if (entity instanceof org.bukkit.entity.ItemFrame frame && frame.getPersistentDataContainer().has(lockedFrameRotation, PersistentDataType.BYTE)) {
                event.setCancelled(true); return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void applyMobNameRules(PlayerInteractEntityEvent event) {
        if (!(event.getRightClicked() instanceof LivingEntity mob)) return;
        ItemStack held = event.getHand() == EquipmentSlot.HAND ? event.getPlayer().getInventory().getItemInMainHand() : event.getPlayer().getInventory().getItemInOffHand();
        if (held.getType() != Material.NAME_TAG) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> applyNameRules(mob));
    }

    private void applyNameRules(LivingEntity mob) {
        if (!mob.isValid() || mob.getCustomName() == null) return;
        String name = mob.getCustomName().trim().toLowerCase(java.util.Locale.ROOT);
        var pdc = mob.getPersistentDataContainer();
        if (plugin.getConfig().getBoolean("features.named-mob-silencing", true) && isSilenceName(name)) {
            if (!pdc.has(silencedByName, PersistentDataType.BYTE)) {
                pdc.set(originalSilent, PersistentDataType.BYTE, mob.isSilent() ? (byte) 1 : (byte) 0);
                pdc.set(originalNameVisible, PersistentDataType.BYTE, mob.isCustomNameVisible() ? (byte) 1 : (byte) 0);
                if (mob instanceof org.bukkit.entity.Wither wither && wither.getBossBar() != null)
                    pdc.set(originalWitherBarVisible, PersistentDataType.BYTE, wither.getBossBar().isVisible() ? (byte) 1 : (byte) 0);
                pdc.set(silencedByName, PersistentDataType.BYTE, (byte) 1);
            }
            mob.setSilent(true);
            mob.setCustomNameVisible(false);
            if (mob instanceof org.bukkit.entity.Wither wither && wither.getBossBar() != null) wither.getBossBar().setVisible(false);
        } else if (pdc.has(silencedByName, PersistentDataType.BYTE)) {
            restoreSilence(mob);
        }

        if (mob instanceof org.bukkit.entity.Ageable ageable) {
            if (plugin.getConfig().getBoolean("features.named-mob-baby-lock", true) && name.equals("baby")) {
                if (!pdc.has(babyLockByName, PersistentDataType.BYTE)) {
                    pdc.set(originalBabyAgeLock, PersistentDataType.BYTE, ageable.getAgeLock() ? (byte) 1 : (byte) 0);
                    pdc.set(babyLockByName, PersistentDataType.BYTE, (byte) 1);
                }
                if (ageable.isAdult()) ageable.setBaby();
                ageable.setAgeLock(true);
            } else if (pdc.has(babyLockByName, PersistentDataType.BYTE)) {
                restoreBabyLock(ageable);
            }
        }
    }

    public void scanLoadedMobs() {
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            for (org.bukkit.Chunk chunk : world.getLoadedChunks()) {
                for (Entity entity : chunk.getEntities()) if (entity instanceof LivingEntity mob) applyNameRules(mob);
            }
        }
    }

    public void restoreAll() {
        for (org.bukkit.World world : plugin.getServer().getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof LivingEntity mob)) continue;
                var pdc = mob.getPersistentDataContainer();
                if (pdc.has(silencedByName, PersistentDataType.BYTE)) restoreSilence(mob);
                if (mob instanceof org.bukkit.entity.Ageable ageable && pdc.has(babyLockByName, PersistentDataType.BYTE))
                    restoreBabyLock(ageable);
            }
        }
    }

    private void restoreSilence(LivingEntity mob) {
        var pdc = mob.getPersistentDataContainer();
        mob.setSilent(pdc.getOrDefault(originalSilent, PersistentDataType.BYTE, (byte) 0) != 0);
        mob.setCustomNameVisible(pdc.getOrDefault(originalNameVisible, PersistentDataType.BYTE, (byte) 1) != 0);
        pdc.remove(silencedByName);
        pdc.remove(originalSilent);
        pdc.remove(originalNameVisible);
        if (mob instanceof org.bukkit.entity.Wither wither && wither.getBossBar() != null) {
            wither.getBossBar().setVisible(pdc.getOrDefault(originalWitherBarVisible, PersistentDataType.BYTE, (byte) 1) != 0);
            pdc.remove(originalWitherBarVisible);
        }
    }

    private void restoreBabyLock(org.bukkit.entity.Ageable ageable) {
        var pdc = ageable.getPersistentDataContainer();
        ageable.setAgeLock(pdc.getOrDefault(originalBabyAgeLock, PersistentDataType.BYTE, (byte) 0) != 0);
        pdc.remove(babyLockByName);
        pdc.remove(originalBabyAgeLock);
    }

    private boolean isSilenceName(String name) {
        return name.equals("muted") || name.equals("silenced") || name.equals("silent") || name.equals("silence me");
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void babyNamePreventsGrowth(EntityTransformEvent event) {
        if (!(event.getEntity() instanceof org.bukkit.entity.Ageable ageable)) return;
        String name = ageable.getCustomName();
        if (name != null && name.trim().equalsIgnoreCase("baby")) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void glowBerryGlow(PlayerItemConsumeEvent event) {
        if (event.getItem().getType() != Material.GLOW_BERRIES || !plugin.getConfig().getBoolean("features.glow-berries-glowing", true)) return;
        Player player = event.getPlayer();
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.GLOWING, 200, 0, true, true));
        });
    }
}
