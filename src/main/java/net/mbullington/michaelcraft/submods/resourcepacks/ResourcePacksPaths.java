package net.mbullington.michaelcraft.submods.resourcepacks;

import net.mbullington.michaelcraft.Michaelcraft;

import java.io.File;

/**
 * Path constants for the resourcepacks submod.
 * Similar to PaxiCommon in Paxi 1.19.
 */
public class ResourcePacksPaths {

    public static File BASE_DIRECTORY;
    public static File RESOURCE_PACK_DIRECTORY;
    public static File ORDERING_FILE;

    /**
     * Initialize all paths and create directories if needed.
     *
     * @param configDir The Minecraft config directory
     */
    public static void init(File configDir) {
        BASE_DIRECTORY = new File(configDir, "michaelcraft");
        RESOURCE_PACK_DIRECTORY = new File(BASE_DIRECTORY, "resourcepacks");
        ORDERING_FILE = new File(BASE_DIRECTORY, "resourcepack_load_order.json");

        if (!RESOURCE_PACK_DIRECTORY.exists()) {
            if (RESOURCE_PACK_DIRECTORY.mkdirs()) {
                Michaelcraft.LOGGER.info("Created resourcepacks directory at {}", RESOURCE_PACK_DIRECTORY.getPath());
            } else {
                Michaelcraft.LOGGER.error("Failed to create resourcepacks directory at {}", RESOURCE_PACK_DIRECTORY.getPath());
            }
        }
    }

}
