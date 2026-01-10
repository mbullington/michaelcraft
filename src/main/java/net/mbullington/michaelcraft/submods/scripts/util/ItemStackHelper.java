package net.mbullington.michaelcraft.submods.scripts.util;

import net.mbullington.michaelcraft.Michaelcraft;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreDictionary;

import java.util.List;

/**
 * Utility class for parsing item IDs to ItemStack objects.
 * Supports formats:
 * - "minecraft:iron_ingot"
 * - "minecraft:iron_ingot@0" (with metadata using @)
 * - "minecraft:iron_ingot:0" (with metadata using :, CraftTweaker2 style)
 * - "ore:ingotIron" (ore dictionary lookup)
 */
public class ItemStackHelper {

    /**
     * Parse an item ID string to an ItemStack.
     * Supports ore dictionary lookups via "ore:*" format.
     * Supports both @ and : for metadata separator (CraftTweaker2 uses :).
     *
     * @param itemId Item ID in format "modid:item", "modid:item@metadata", "modid:item:metadata", or "ore:oreDictName"
     * @return ItemStack (first item from ore dictionary if ore: format), or null if invalid
     */
    public static ItemStack parseItemStack(String itemId) {
        if (itemId == null || itemId.isEmpty()) {
            return null;
        }

        // Check for ore dictionary format
        if (itemId.startsWith("ore:")) {
            String oreName = itemId.substring(4); // Remove "ore:" prefix
            List<ItemStack> ores = OreDictionary.getOres(oreName, false);
            if (ores.isEmpty()) {
                Michaelcraft.LOGGER.warn("No items found in ore dictionary: {}", oreName);
                return null;
            }
            // Return first item from ore dictionary
            ItemStack first = ores.get(0).copy();
            first.setCount(1);
            return first;
        }

        // Support both @ and : for metadata separator
        // CraftTweaker2 uses : format (e.g., "modid:item:metadata")
        String itemName;
        int metadata = 0;

        // Check for : separator first (CraftTweaker2 style)
        int colonIndex = itemId.lastIndexOf(':');
        if (colonIndex > 0 && colonIndex < itemId.length() - 1) {
            // Check if there's a number after the last colon
            String afterColon = itemId.substring(colonIndex + 1);
            try {
                metadata = Integer.parseInt(afterColon);
                itemName = itemId.substring(0, colonIndex);
            } catch (NumberFormatException e) {
                // Not a metadata separator, treat as part of item name
                itemName = itemId;
                metadata = 0;
            }
        } else {
            // Try @ separator as fallback
            String[] parts = itemId.split("@");
            itemName = parts[0];
            if (parts.length > 1) {
                try {
                    metadata = Integer.parseInt(parts[1]);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }

        ResourceLocation resourceLocation = new ResourceLocation(itemName);
        Item item = ForgeRegistries.ITEMS.getValue(resourceLocation);

        if (item == null) {
            return null;
        }

        return new ItemStack(item, 1, metadata);
    }

    /**
     * Parse an item ID string to an ItemStack with a specific stack size.
     *
     * @param itemId Item ID in format "modid:item", "modid:item@metadata", "modid:item:metadata", or "ore:oreDictName"
     * @param stackSize Stack size
     * @return ItemStack, or null if invalid
     */
    public static ItemStack parseItemStack(String itemId, int stackSize) {
        ItemStack stack = parseItemStack(itemId);
        if (stack != null) {
            stack.setCount(stackSize);
        }
        return stack;
    }

    /**
     * Get all ItemStacks from an ore dictionary entry.
     * Returns empty list if not an ore dictionary entry or if entry doesn't exist.
     *
     * @param itemId Item ID, supports "ore:oreDictName" format
     * @return List of ItemStacks from ore dictionary, or empty list if not ore dict or invalid
     */
    public static java.util.List<ItemStack> getOreDictionaryStacks(String itemId) {
        if (itemId == null || itemId.isEmpty() || !itemId.startsWith("ore:")) {
            return java.util.Collections.emptyList();
        }

        String oreName = itemId.substring(4); // Remove "ore:" prefix
        return OreDictionary.getOres(oreName, false);
    }

    /**
     * Check if an item ID is an ore dictionary reference.
     *
     * @param itemId Item ID to check
     * @return true if itemId starts with "ore:"
     */
    public static boolean isOreDictionary(String itemId) {
        return itemId != null && itemId.startsWith("ore:");
    }

}

