package net.mbullington.michaelcraft.submods.scripts.api;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.scripts.ScriptsRegistrationHandler;
import net.mbullington.michaelcraft.submods.scripts.util.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;

/**
 * JavaScript API for JEI integration.
 * Exposed to scripts as the "jei" object.
 */
public class JEIAPI {

    /**
     * Remove all recipes for an item and hide it from JEI.
     *
     * @param itemId Item ID to remove and hide
     */
    public static void removeAndHide(String itemId) {
        try {
            // Queue recipe removal
            ScriptsRegistrationHandler.queueRemoval(itemId);

            // Queue JEI hide
            if (Loader.isModLoaded("jei")) {
                queueJEIHide(itemId);
            }

            Michaelcraft.LOGGER.debug("Queued removeAndHide for: {}", itemId);
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Error in removeAndHide for {}: {}", itemId, e.getMessage());
        }
    }

    /**
     * Hide an item from JEI without removing its recipes.
     *
     * @param itemId Item ID to hide
     */
    public static void hide(String itemId) {
        try {
            if (Loader.isModLoaded("jei")) {
                queueJEIHide(itemId);
            }

            Michaelcraft.LOGGER.debug("Queued JEI hide for: {}", itemId);
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Error in hide for {}: {}", itemId, e.getMessage());
        }
    }

    /**
     * Queue an item to be hidden from JEI.
     * Uses reflection to avoid compile-time dependency on JEI.
     */
    private static void queueJEIHide(String itemId) {
        try {
            // Store the item ID string - we'll parse it later when items are registered
            Class<?> pluginClass = Class.forName("net.mbullington.michaelcraft.submods.scripts.jei.ScriptsJEIPlugin");
            java.lang.reflect.Method queueHideMethod = pluginClass.getMethod("queueHideById", String.class);
            queueHideMethod.invoke(null, itemId);
        } catch (ClassNotFoundException e) {
            Michaelcraft.LOGGER.debug("JEI plugin not available: {}", e.getMessage());
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Failed to queue JEI hide: {}", e.getMessage());
        }
    }

    /**
     * Apply pending JEI hide operations.
     * Called after JEI is initialized.
     * 
     * @return true if operations were applied successfully
     */
    public static boolean applyPendingHides() {
        if (!Loader.isModLoaded("jei")) {
            return true; // Nothing to do
        }

        try {
            Class<?> pluginClass = Class.forName("net.mbullington.michaelcraft.submods.scripts.jei.ScriptsJEIPlugin");
            
            // Check if JEI is ready
            java.lang.reflect.Method isReadyMethod = pluginClass.getMethod("isReady");
            Boolean ready = (Boolean) isReadyMethod.invoke(null);
            
            if (!ready) {
                return false; // Retry later
            }

            // Apply pending hides
            java.lang.reflect.Method applyMethod = pluginClass.getMethod("applyPendingHides");
            applyMethod.invoke(null);
            return true;
        } catch (ClassNotFoundException e) {
            Michaelcraft.LOGGER.debug("JEI plugin not available");
            return true;
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Failed to apply JEI hides: {}", e.getMessage());
            return true;
        }
    }
}
