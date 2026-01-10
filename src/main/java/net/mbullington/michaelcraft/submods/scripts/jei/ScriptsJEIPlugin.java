package net.mbullington.michaelcraft.submods.scripts.jei;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.scripts.util.ItemStackHelper;
import net.minecraft.item.ItemStack;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.ingredients.IIngredientBlacklist;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI plugin for the scripts submod.
 * Handles hiding items from JEI.
 */
@JEIPlugin
public class ScriptsJEIPlugin implements IModPlugin {

    private static final List<String> pendingHideIds = new ArrayList<>();
    private static IIngredientBlacklist blacklist;

    /**
     * Queue an item to be hidden from JEI by item ID string.
     * Used because items may not be registered yet when scripts run.
     */
    public static void queueHideById(String itemId) {
        if (itemId != null && !itemId.isEmpty()) {
            pendingHideIds.add(itemId);
        }
    }

    /**
     * Queue an item to be hidden from JEI.
     */
    public static void queueHide(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            // Convert to string representation for later parsing
            String itemId = stack.getItem().getRegistryName() + ":" + stack.getMetadata();
            pendingHideIds.add(itemId);
        }
    }

    /**
     * Check if JEI plugin is ready.
     */
    public static boolean isReady() {
        return blacklist != null;
    }

    /**
     * Apply any pending hides that were queued before JEI was ready.
     */
    public static void applyPendingHides() {
        if (blacklist == null) {
            Michaelcraft.LOGGER.debug("JEI blacklist not available yet");
            return;
        }

        if (pendingHideIds.isEmpty()) {
            return;
        }

        int count = 0;
        for (String itemId : pendingHideIds) {
            try {
                ItemStack stack = ItemStackHelper.parseItemStack(itemId);
                if (stack != null && !stack.isEmpty()) {
                    blacklist.addIngredientToBlacklist(stack);
                    count++;
                    Michaelcraft.LOGGER.debug("Hid item from JEI: {}", itemId);
                } else {
                    Michaelcraft.LOGGER.warn("Invalid item ID for JEI hide: {}", itemId);
                }
            } catch (Exception e) {
                Michaelcraft.LOGGER.debug("Failed to hide item from JEI: {}", e.getMessage());
            }
        }

        if (count > 0) {
            Michaelcraft.LOGGER.info("Hid {} items from JEI", count);
        }
        pendingHideIds.clear();
    }

    /**
     * Get the number of pending hides.
     */
    public static int getPendingCount() {
        return pendingHideIds.size();
    }

    @Override
    public void register(IModRegistry registry) {
        blacklist = registry.getJeiHelpers().getIngredientBlacklist();
        Michaelcraft.LOGGER.debug("JEI plugin registered, blacklist available");

        // Apply any items that were queued before JEI was ready
        applyPendingHides();
    }
}
