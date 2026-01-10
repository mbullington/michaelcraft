package net.mbullington.michaelcraft.submods.scripts.api;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.scripts.ScriptsRegistrationHandler;

import java.util.Map;

/**
 * JavaScript API for recipe manipulation.
 * Exposed to scripts as the "recipe" object.
 * 
 * Recipes are queued during script execution and applied during the 
 * RegistryEvent.Register&lt;IRecipe&gt; event.
 */
public class RecipeAPI {

    /**
     * Remove all recipes that produce the specified output item.
     *
     * @param outputItemId Item ID in format "modid:item", "modid:item:metadata", or "modid:item@metadata"
     */
    public static void removeAll(String outputItemId) {
        try {
            // Validate the item ID first (deferred - items may not be registered yet)
            // Queue for removal during registry event
            ScriptsRegistrationHandler.queueRemoval(outputItemId);
            Michaelcraft.LOGGER.debug("Queued recipe removal for: {}", outputItemId);
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Error queueing recipe removal for {}: {}", outputItemId, e.getMessage());
        }
    }

    /**
     * Add a shaped crafting recipe.
     *
     * @param outputId Output item ID
     * @param pattern Recipe pattern (array of strings, e.g., ["AAA", "A A", "AAA"])
     * @param ingredients Map of character to item ID (e.g., {"A": "minecraft:iron_ingot"})
     */
    public static void addShaped(String outputId, String[] pattern, Map<String, String> ingredients) {
        try {
            // Validate pattern early
            if (pattern == null || pattern.length == 0 || pattern.length > 3) {
                Michaelcraft.LOGGER.warn("Invalid pattern for shaped recipe {}: pattern must be 1-3 lines", outputId);
                return;
            }

            int width = pattern[0].length();
            for (String line : pattern) {
                if (line.length() != width) {
                    Michaelcraft.LOGGER.warn("Invalid pattern for shaped recipe {}: all lines must have same width", outputId);
                    return;
                }
                if (width > 3) {
                    Michaelcraft.LOGGER.warn("Invalid pattern for shaped recipe {}: width must be <= 3", outputId);
                    return;
                }
            }

            // Queue for addition during registry event
            ScriptsRegistrationHandler.queueShapedRecipe(outputId, pattern, ingredients);
            Michaelcraft.LOGGER.debug("Queued shaped recipe for: {}", outputId);
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Error queueing shaped recipe for {}: {}", outputId, e.getMessage());
        }
    }

    /**
     * Add a shapeless crafting recipe.
     *
     * @param outputId Output item ID
     * @param ingredients Array of item IDs
     */
    public static void addShapeless(String outputId, String[] ingredients) {
        try {
            // Validate ingredients early
            if (ingredients == null || ingredients.length == 0 || ingredients.length > 9) {
                Michaelcraft.LOGGER.warn("Invalid ingredients for shapeless recipe {}: must have 1-9 ingredients", outputId);
                return;
            }

            // Queue for addition during registry event
            ScriptsRegistrationHandler.queueShapelessRecipe(outputId, ingredients);
            Michaelcraft.LOGGER.debug("Queued shapeless recipe for: {}", outputId);
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Error queueing shapeless recipe for {}: {}", outputId, e.getMessage());
        }
    }
}
