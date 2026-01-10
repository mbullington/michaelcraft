/**
 * TypeScript definitions for Michaelcraft Scripts API
 * 
 * Usage: Add this reference to your JavaScript files for IntelliSense support:
 * /// <reference path=".minecraft/scripts/scripts-api.d.ts" />
 */

/**
 * Recipe manipulation API
 */
declare namespace recipe {
    /**
     * Remove all recipes that produce the specified output item.
     * @param outputId Item ID in format "modid:item", "modid:item@metadata", or "modid:item:metadata" (CraftTweaker2 style)
     * @example recipe.removeAll("minecraft:iron_ingot");
     * @example recipe.removeAll("xreliquary:mob_ingredient:11");
     */
    function removeAll(outputId: string): void;

    /**
     * Add a shaped crafting recipe.
     * @param outputId Output item ID
     * @param pattern Recipe pattern (array of strings, e.g., ["AAA", "A A", "AAA"])
     * @param ingredients Map of character to item ID. Supports:
     *   - Regular items: "minecraft:iron_ingot"
     *   - Items with metadata: "minecraft:wool@0" or "minecraft:wool:0" (CraftTweaker2 style)
     *   - Ore dictionary: "ore:ingotIron" (accepts any item in that ore dictionary entry)
     * @example recipe.addShaped("minecraft:golden_apple", ["GGG", "GAG", "GGG"], {G: "minecraft:gold_ingot", A: "minecraft:apple"});
     * @example recipe.addShaped("minecraft:iron_block", ["III", "III", "III"], {I: "ore:ingotIron"});
     * @example recipe.addShaped("xreliquary:mob_ingredient:11", ["XXX", "X X", "XXX"], {X: "minecraft:bone"});
     */
    function addShaped(outputId: string, pattern: string[], ingredients: Record<string, string>): void;

    /**
     * Add a shapeless crafting recipe.
     * @param outputId Output item ID
     * @param ingredients Array of item IDs. Supports:
     *   - Regular items: "minecraft:wheat"
     *   - Items with metadata: "minecraft:wool@0" or "minecraft:wool:0" (CraftTweaker2 style)
     *   - Ore dictionary: "ore:ingotIron" (accepts any item in that ore dictionary entry)
     * @example recipe.addShapeless("minecraft:bread", ["minecraft:wheat", "minecraft:wheat", "minecraft:wheat"]);
     * @example recipe.addShapeless("minecraft:iron_block", ["ore:ingotIron", "ore:ingotIron", "ore:ingotIron", "ore:ingotIron", "ore:ingotIron", "ore:ingotIron", "ore:ingotIron", "ore:ingotIron", "ore:ingotIron"]);
     */
    function addShapeless(outputId: string, ingredients: string[]): void;
}

/**
 * JEI integration API
 */
declare namespace jei {
    /**
     * Remove all recipes for an item and hide it from JEI.
     * @param itemId Item ID to remove and hide
     * @example jei.removeAndHide("minecraft:diamond_sword");
     */
    function removeAndHide(itemId: string): void;
}

/**
 * Convenience function: Remove all recipes for an item and hide it from JEI.
 * Equivalent to jei.removeAndHide()
 * @param itemId Item ID to remove and hide
 * @example removeAndHide("minecraft:diamond_sword");
 */
declare function removeAndHide(itemId: string): void;

