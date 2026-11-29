package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipeFeatures {
    private RecipeFeatures() {}

    private static NamespacedKey cobblestoneToGravel(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "stonecutter_cobblestone_to_gravel");
    }

    private static NamespacedKey gravelToSand(JavaPlugin plugin) {
        return new NamespacedKey(plugin, "stonecutter_gravel_to_sand");
    }

    public static void register(JavaPlugin plugin) {
        plugin.getServer().removeRecipe(cobblestoneToGravel(plugin));
        plugin.getServer().removeRecipe(gravelToSand(plugin));
        plugin.getServer().addRecipe(new StonecuttingRecipe(
                cobblestoneToGravel(plugin),
                new ItemStack(Material.GRAVEL),
                new RecipeChoice.MaterialChoice(Material.COBBLESTONE)));
        plugin.getServer().addRecipe(new StonecuttingRecipe(
                gravelToSand(plugin),
                new ItemStack(Material.SAND),
                new RecipeChoice.MaterialChoice(Material.GRAVEL)));
    }

    public static void unregister(JavaPlugin plugin) {
        plugin.getServer().removeRecipe(cobblestoneToGravel(plugin));
        plugin.getServer().removeRecipe(gravelToSand(plugin));
    }
}
