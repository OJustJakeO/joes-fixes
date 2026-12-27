package uk.joesfixes;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import uk.joesfixes.commands.SpecialBreakCommand;
import uk.joesfixes.features.AxeCoralFeature;
import uk.joesfixes.features.BeaconFeature;
import uk.joesfixes.features.BrandingFeature;
import uk.joesfixes.features.ClaimFeatures;
import uk.joesfixes.features.CompostFeature;
import uk.joesfixes.features.ContainerFeatures;
import uk.joesfixes.features.CoreFeatures;
import uk.joesfixes.features.DispenserFeatures;
import uk.joesfixes.features.DragonFeature;
import uk.joesfixes.features.GrindstoneFeature;
import uk.joesfixes.features.MendingFeature;
import uk.joesfixes.features.MiscFeatures;
import uk.joesfixes.features.PerPlayerLootFeature;
import uk.joesfixes.features.PlacementFeatures;
import uk.joesfixes.features.PortalFeature;
import uk.joesfixes.features.RecipeFeatures;
import uk.joesfixes.features.ServerRestrictions;
import uk.joesfixes.features.SpawnRules;
import uk.joesfixes.features.StructureRespawnFeature;
import uk.joesfixes.features.TurtleDayFeature;
import uk.joesfixes.features.VillagerAIRestriction;
import uk.joesfixes.features.WorldFeatures;

public final class JoesFixes extends JavaPlugin {
    private MendingFeature mendingFeature;
    private SpecialBreakCommand specialBreakCommand;
    private ContainerFeatures containerFeatures;
    private PerPlayerLootFeature perPlayerLootFeature;
    private VillagerAIRestriction villagerAIRestriction;
    private CoreFeatures coreFeatures;
    private UpdateManager updateManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        updateManager = new UpdateManager(this);
        getServer().getPluginManager().registerEvents(new BrandingFeature(this), this);
        coreFeatures = new CoreFeatures(this);
        getServer().getPluginManager().registerEvents(coreFeatures, this);
        coreFeatures.scanLoadedMobs();
        getServer().getPluginManager().registerEvents(new CompostFeature(this), this);
        getServer().getPluginManager().registerEvents(new ClaimFeatures(this), this);
        getServer().getPluginManager().registerEvents(new WorldFeatures(this), this);
        getServer().getPluginManager().registerEvents(new DragonFeature(this), this);
        getServer().getPluginManager().registerEvents(new GrindstoneFeature(this), this);
        getServer().getPluginManager().registerEvents(new SpawnRules(this), this);
        containerFeatures = new ContainerFeatures(this);
        getServer().getPluginManager().registerEvents(containerFeatures, this);
        getServer().getPluginManager().registerEvents(new PortalFeature(this), this);
        getServer().getPluginManager().registerEvents(new PlacementFeatures(this), this);
        getServer().getPluginManager().registerEvents(new DispenserFeatures(this), this);
        getServer().getPluginManager().registerEvents(new BeaconFeature(this), this);
        getServer().getPluginManager().registerEvents(new StructureRespawnFeature(this), this);
        perPlayerLootFeature = new PerPlayerLootFeature(this);
        getServer().getPluginManager().registerEvents(perPlayerLootFeature, this);
        getServer().getPluginManager().registerEvents(new MiscFeatures(this), this);
        getServer().getPluginManager().registerEvents(new ServerRestrictions(this), this);
        getServer().getPluginManager().registerEvents(new AxeCoralFeature(this), this);
        villagerAIRestriction = new VillagerAIRestriction(this);
        getServer().getPluginManager().registerEvents(villagerAIRestriction, this);
        villagerAIRestriction.scanLoadedChunks();
        TurtleDayFeature turtleFeature = new TurtleDayFeature(this);
        getServer().getPluginManager().registerEvents(turtleFeature, this);
        turtleFeature.scanLoadedChunks();
        getServer().getScheduler().runTaskTimer(this, turtleFeature, 1200L, 1200L);
        mendingFeature = new MendingFeature(this);
        getServer().getPluginManager().registerEvents(mendingFeature, this);
        specialBreakCommand = new SpecialBreakCommand(this);
        RecipeFeatures.register(this);
        getLogger().info(getName() + " " + getDescription().getVersion() + " enabled.");
    }

    public java.io.File getPluginJar() {
        return getFile();
    }

    @Override
    public void onDisable() {
        if (containerFeatures != null) containerFeatures.saveAll();
        if (perPlayerLootFeature != null) perPlayerLootFeature.saveAll();
        if (villagerAIRestriction != null) villagerAIRestriction.restoreAll();
        if (coreFeatures != null) coreFeatures.restoreAll();
        RecipeFeatures.unregister(this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("iwanttobreakthisblock")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("This command can only be used in-game.");
                return true;
            }
            return specialBreakCommand.execute(player);
        }
        if (command.getName().equalsIgnoreCase("sneakclickmending")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("This command can only be used in-game.");
                return true;
            }
            byte current = player.getPersistentDataContainer().getOrDefault(
                    mendingFeature.getToggleKey(), PersistentDataType.BYTE, (byte) 1);
            byte next = (byte) (current == 0 ? 1 : 0);
            player.getPersistentDataContainer().set(mendingFeature.getToggleKey(), PersistentDataType.BYTE, next);
            player.sendMessage(next == 1 ? ChatColor.GREEN + "Sneak-click mending enabled."
                    : ChatColor.YELLOW + "Sneak-click mending disabled.");
            return true;
        }
        if (!command.getName().equalsIgnoreCase("joesfixes")) return false;
        if (!sender.hasPermission("joesfixes.admin")) {
            sender.sendMessage(ChatColor.RED + "You do not have permission.");
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage(ChatColor.GREEN + "Joe's Fix's configuration reloaded.");
            return true;
        }
        sender.sendMessage(ChatColor.YELLOW + "Usage: /joesfixes reload");
        return true;
    }
}
