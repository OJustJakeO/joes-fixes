package uk.joesfixes.features;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.StonecuttingRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipeFeatures {
    private RecipeFeatures() {}

    public static void register(JavaPlugin plugin) {
        plugin.getServer().addRecipe(new StonecuttingRecipe(
                new NamespacedKey(plugin, "stonecutter_cobblestone_to_gravel"),
                new ItemStack(Material.GRAVEL),
                new RecipeChoice.MaterialChoice(Material.COBBLESTONE)));
        plugin.getServer().addRecipe(new StonecuttingRecipe(
                new NamespacedKey(plugin, "stonecutter_gravel_to_sand"),
                new ItemStack(Material.SAND),
                new RecipeChoice.MaterialChoice(Material.GRAVEL)));
    }
}
