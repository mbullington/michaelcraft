package net.mbullington.michaelcraft.submods.scripts;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submods.scripts.util.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistryModifiable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handles recipe registration through Forge's registry event system.
 * Uses @Mod.EventBusSubscriber to ensure it's registered before registry events fire.
 * 
 * Scripts are loaded during static initialization (before any events fire).
 */
@Mod.EventBusSubscriber(modid = Reference.MOD_ID)
public class ScriptsRegistrationHandler {

    private static final List<PendingRecipe> pendingRecipes = new ArrayList<>();
    private static final Set<String> pendingRemovals = new HashSet<>();
    private static int recipeCounter = 0;
    private static boolean scriptsLoaded = false;

    // Static initialization - load scripts before any events fire
    static {
        loadScriptsEarly();
    }

    /**
     * Load scripts during static initialization.
     * This happens before any Forge events fire.
     */
    private static void loadScriptsEarly() {
        if (scriptsLoaded) {
            return;
        }
        scriptsLoaded = true;

        try {
            // Initialize paths
            java.io.File minecraftDir = findMinecraftDir();
            if (minecraftDir == null) {
                Michaelcraft.LOGGER.warn("Could not find Minecraft directory for early script loading");
                return;
            }

            java.io.File scriptsDir = new java.io.File(minecraftDir, "scripts");
            if (!scriptsDir.exists()) {
                scriptsDir.mkdirs();
                Michaelcraft.LOGGER.info("Created scripts directory: {}", scriptsDir.getPath());
            }

            // Find script files
            java.io.File[] scriptFiles = scriptsDir.listFiles((dir, name) -> name.endsWith(".js"));
            if (scriptFiles == null || scriptFiles.length == 0) {
                Michaelcraft.LOGGER.info("No scripts found in {}", scriptsDir.getPath());
                return;
            }

            // Sort for consistent order
            java.util.Arrays.sort(scriptFiles, (a, b) -> a.getName().compareToIgnoreCase(b.getName()));

            Michaelcraft.LOGGER.info("Early loading {} script(s) for recipe registration...", scriptFiles.length);

            // Create JS engine and execute scripts
            JavaScriptEngine engine = new JavaScriptEngine();
            int successCount = 0;
            int errorCount = 0;

            for (java.io.File scriptFile : scriptFiles) {
                try {
                    Michaelcraft.LOGGER.info("Running script: {}", scriptFile.getName());
                    engine.execute(scriptFile);
                    successCount++;
                    Michaelcraft.LOGGER.info("Script '{}' executed successfully", scriptFile.getName());
                } catch (Exception e) {
                    errorCount++;
                    Michaelcraft.LOGGER.error("Script '{}' failed: {}", scriptFile.getName(), e.getMessage());
                }
            }

            engine.close();
            Michaelcraft.LOGGER.info("Script execution complete: {} succeeded, {} failed", successCount, errorCount);

        } catch (Exception e) {
            Michaelcraft.LOGGER.error("Failed to load scripts early: {}", e.getMessage());
        }
    }

    /**
     * Find the Minecraft directory.
     */
    private static java.io.File findMinecraftDir() {
        // Try common locations
        String[] possiblePaths = {
            System.getProperty("user.dir"),
            ".",
            "..",
        };

        for (String path : possiblePaths) {
            java.io.File dir = new java.io.File(path);
            // Check if this looks like a Minecraft run directory
            if (new java.io.File(dir, "config").exists() || 
                new java.io.File(dir, "mods").exists() ||
                new java.io.File(dir, "saves").exists()) {
                return dir;
            }
        }

        // Fall back to user.dir
        return new java.io.File(System.getProperty("user.dir"));
    }

    /**
     * Queue a shaped recipe to be added during registry event.
     */
    public static void queueShapedRecipe(String outputId, String[] pattern, Map<String, String> ingredients) {
        pendingRecipes.add(new PendingShapedRecipe(outputId, pattern, ingredients));
        Michaelcraft.LOGGER.debug("Queued shaped recipe for: {}", outputId);
    }

    /**
     * Queue a shapeless recipe to be added during registry event.
     */
    public static void queueShapelessRecipe(String outputId, String[] ingredients) {
        pendingRecipes.add(new PendingShapelessRecipe(outputId, ingredients));
        Michaelcraft.LOGGER.debug("Queued shapeless recipe for: {}", outputId);
    }

    /**
     * Queue an item for recipe removal during registry event.
     */
    public static void queueRemoval(String outputItemId) {
        pendingRemovals.add(outputItemId);
        Michaelcraft.LOGGER.debug("Queued recipe removal for: {}", outputItemId);
    }

    /**
     * Handle the recipe registry event.
     */
    @SubscribeEvent
    public static void onRecipeRegister(RegistryEvent.Register<IRecipe> event) {
        if (pendingRecipes.isEmpty() && pendingRemovals.isEmpty()) {
            return;
        }

        Michaelcraft.LOGGER.info("Processing {} queued recipe operations...", 
            pendingRecipes.size() + pendingRemovals.size());

        IForgeRegistryModifiable<IRecipe> registry = (IForgeRegistryModifiable<IRecipe>) event.getRegistry();

        // Process removals first - replace with disabled recipes to preserve registry names
        // (completely removing recipes breaks advancements that reference them)
        int removedCount = 0;
        List<RecipeReplacement> toReplace = new ArrayList<>();
        
        for (String outputItemId : pendingRemovals) {
            try {
                ItemStack targetOutput = ItemStackHelper.parseItemStack(outputItemId);
                if (targetOutput == null || targetOutput.isEmpty()) {
                    Michaelcraft.LOGGER.warn("Invalid item ID for recipe removal: {}", outputItemId);
                    continue;
                }

                // Find recipes with matching output
                for (IRecipe recipe : registry) {
                    try {
                        ItemStack recipeOutput = recipe.getRecipeOutput();
                        if (!recipeOutput.isEmpty() && ItemStack.areItemsEqual(recipeOutput, targetOutput)) {
                            ResourceLocation name = recipe.getRegistryName();
                            if (name != null) {
                                toReplace.add(new RecipeReplacement(name, recipeOutput.copy()));
                            }
                        }
                    } catch (Exception e) {
                        Michaelcraft.LOGGER.debug("Error checking recipe for removal: {}", e.getMessage());
                    }
                }
            } catch (Exception e) {
                Michaelcraft.LOGGER.warn("Error processing removal for {}: {}", outputItemId, e.getMessage());
            }
        }

        // Replace recipes with disabled versions
        for (RecipeReplacement replacement : toReplace) {
            try {
                // Remove the original recipe
                registry.remove(replacement.name);
                
                // Register a disabled recipe with the same name
                DisabledRecipe disabled = new DisabledRecipe(replacement.originalOutput);
                disabled.setRegistryName(replacement.name);
                registry.register(disabled);
                
                removedCount++;
                Michaelcraft.LOGGER.debug("Disabled recipe: {}", replacement.name);
            } catch (Exception e) {
                Michaelcraft.LOGGER.warn("Failed to disable recipe {}: {}", replacement.name, e.getMessage());
            }
        }

        if (removedCount > 0) {
            Michaelcraft.LOGGER.info("Disabled {} recipes", removedCount);
        }

        // Process additions
        int addedCount = 0;
        for (PendingRecipe pending : pendingRecipes) {
            try {
                IRecipe recipe = pending.createRecipe();
                if (recipe != null) {
                    recipe.setRegistryName(pending.getRegistryName());
                    registry.register(recipe);
                    addedCount++;
                    Michaelcraft.LOGGER.debug("Added recipe: {}", pending.getRegistryName());
                }
            } catch (Exception e) {
                Michaelcraft.LOGGER.warn("Failed to add recipe {}: {}", pending.outputId, e.getMessage());
            }
        }

        if (addedCount > 0) {
            Michaelcraft.LOGGER.info("Added {} recipes", addedCount);
        }

        // Clear queues
        pendingRecipes.clear();
        pendingRemovals.clear();
    }

    // Base class for pending recipes
    private static abstract class PendingRecipe {
        final String outputId;

        PendingRecipe(String outputId) {
            this.outputId = outputId;
        }

        abstract IRecipe createRecipe();

        ResourceLocation getRegistryName() {
            return new ResourceLocation(Reference.MOD_ID, "script_" + (recipeCounter++) + "_" + 
                outputId.replace(':', '_').replace('@', '_'));
        }
    }

    // Pending shaped recipe
    private static class PendingShapedRecipe extends PendingRecipe {
        final String[] pattern;
        final Map<String, String> ingredients;

        PendingShapedRecipe(String outputId, String[] pattern, Map<String, String> ingredients) {
            super(outputId);
            this.pattern = pattern;
            this.ingredients = ingredients;
        }

        @Override
        IRecipe createRecipe() {
            ItemStack output = ItemStackHelper.parseItemStack(outputId);
            if (output == null || output.isEmpty()) {
                Michaelcraft.LOGGER.warn("Skipping shaped recipe - invalid output item: {}", outputId);
                return null;
            }

            if (pattern == null || pattern.length == 0 || pattern.length > 3) {
                Michaelcraft.LOGGER.warn("Skipping shaped recipe {} - invalid pattern", outputId);
                return null;
            }

            int width = pattern[0].length();
            int height = pattern.length;

            for (String line : pattern) {
                if (line.length() != width || width > 3) {
                    Michaelcraft.LOGGER.warn("Skipping shaped recipe {} - invalid pattern dimensions", outputId);
                    return null;
                }
            }

            // First pass: validate all ingredients exist
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    char key = pattern[y].charAt(x);
                    if (key != ' ') {
                        String itemId = ingredients.get(String.valueOf(key));
                        if (itemId == null) {
                            Michaelcraft.LOGGER.warn("Skipping shaped recipe {} - missing ingredient mapping for key '{}'", outputId, key);
                            return null;
                        }
                        Ingredient ing = createIngredient(itemId);
                        if (ing == null || ing == Ingredient.EMPTY) {
                            Michaelcraft.LOGGER.warn("Skipping shaped recipe {} - invalid ingredient '{}' for key '{}'", outputId, itemId, key);
                            return null;
                        }
                    }
                }
            }

            // Second pass: build the ingredient list (now that we know all are valid)
            NonNullList<Ingredient> ingredientList = NonNullList.create();
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {
                    char key = pattern[y].charAt(x);
                    if (key == ' ') {
                        ingredientList.add(Ingredient.EMPTY);
                    } else {
                        String itemId = ingredients.get(String.valueOf(key));
                        ingredientList.add(createIngredient(itemId));
                    }
                }
            }

            return new ShapedRecipes("", width, height, ingredientList, output);
        }
    }

    // Pending shapeless recipe
    private static class PendingShapelessRecipe extends PendingRecipe {
        final String[] ingredients;

        PendingShapelessRecipe(String outputId, String[] ingredients) {
            super(outputId);
            this.ingredients = ingredients;
        }

        @Override
        IRecipe createRecipe() {
            ItemStack output = ItemStackHelper.parseItemStack(outputId);
            if (output == null || output.isEmpty()) {
                Michaelcraft.LOGGER.warn("Skipping shapeless recipe - invalid output item: {}", outputId);
                return null;
            }

            if (ingredients == null || ingredients.length == 0 || ingredients.length > 9) {
                Michaelcraft.LOGGER.warn("Skipping shapeless recipe {} - must have 1-9 ingredients", outputId);
                return null;
            }

            // First pass: validate all ingredients exist
            for (String itemId : ingredients) {
                Ingredient ing = createIngredient(itemId);
                if (ing == null || ing == Ingredient.EMPTY) {
                    Michaelcraft.LOGGER.warn("Skipping shapeless recipe {} - invalid ingredient '{}'", outputId, itemId);
                    return null;
                }
            }

            // Second pass: build the ingredient list (now that we know all are valid)
            NonNullList<Ingredient> ingredientList = NonNullList.create();
            for (String itemId : ingredients) {
                ingredientList.add(createIngredient(itemId));
            }

            return new ShapelessRecipes("", output, ingredientList);
        }
    }

    /**
     * Helper class for recipe replacement operations.
     */
    private static class RecipeReplacement {
        final ResourceLocation name;
        final ItemStack originalOutput;
        
        RecipeReplacement(ResourceLocation name, ItemStack originalOutput) {
            this.name = name;
            this.originalOutput = originalOutput;
        }
    }

    /**
     * Create an Ingredient from an item ID string.
     */
    private static Ingredient createIngredient(String itemId) {
        try {
            if (ItemStackHelper.isOreDictionary(itemId)) {
                List<ItemStack> oreStacks = ItemStackHelper.getOreDictionaryStacks(itemId);
                if (oreStacks.isEmpty()) {
                    Michaelcraft.LOGGER.warn("No items found in ore dictionary: {}", itemId);
                    return Ingredient.EMPTY;
                }
                return Ingredient.fromStacks(oreStacks.toArray(new ItemStack[0]));
            } else {
                ItemStack stack = ItemStackHelper.parseItemStack(itemId);
                if (stack == null || stack.isEmpty()) {
                    Michaelcraft.LOGGER.warn("Invalid ingredient item ID: {}", itemId);
                    return Ingredient.EMPTY;
                }
                return Ingredient.fromStacks(stack);
            }
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Error creating ingredient from {}: {}", itemId, e.getMessage());
            return Ingredient.EMPTY;
        }
    }
}

