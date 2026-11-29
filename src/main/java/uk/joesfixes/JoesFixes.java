package uk.joesfixes;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;
import uk.joesfixes.features.ClaimFeatures;
import uk.joesfixes.features.CompostFeature;
import uk.joesfixes.features.CoreFeatures;
import uk.joesfixes.features.DragonFeature;
import uk.joesfixes.features.RecipeFeatures;
import uk.joesfixes.features.SpawnRules;
import uk.joesfixes.features.WorldFeatures;

public final class JoesFixes extends JavaPlugin {
    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(new CoreFeatures(this), this);
        getServer().getPluginManager().registerEvents(new CompostFeature(this), this);
        getServer().getPluginManager().registerEvents(new ClaimFeatures(this), this);
        getServer().getPluginManager().registerEvents(new WorldFeatures(this), this);
        getServer().getPluginManager().registerEvents(new DragonFeature(this), this);
        getServer().getPluginManager().registerEvents(new SpawnRules(this), this);
        RecipeFeatures.register(this);
        getLogger().info("Joe's Fix's enabled for Paper 26.3.");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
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