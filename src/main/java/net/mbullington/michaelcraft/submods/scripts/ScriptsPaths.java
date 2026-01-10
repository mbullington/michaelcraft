package net.mbullington.michaelcraft.submods.scripts;

import net.mbullington.michaelcraft.Michaelcraft;

import java.io.File;

/**
 * Path constants for the scripts submod.
 * Scripts are loaded from .minecraft/scripts/*.js
 */
public class ScriptsPaths {

    public static File SCRIPTS_DIRECTORY;

    /**
     * Initialize script directory path.
     * Gets the .minecraft directory by going up from the config directory.
     *
     * @param configDir The Minecraft config directory
     */
    public static void init(File configDir) {
        // configDir is typically .minecraft/config, so parent is .minecraft
        File minecraftDir = configDir.getParentFile();
        SCRIPTS_DIRECTORY = new File(minecraftDir, "scripts");

        if (!SCRIPTS_DIRECTORY.exists()) {
            if (SCRIPTS_DIRECTORY.mkdirs()) {
                Michaelcraft.LOGGER.info("Created scripts directory at {}", SCRIPTS_DIRECTORY.getPath());
            } else {
                Michaelcraft.LOGGER.error("Failed to create scripts directory at {}", SCRIPTS_DIRECTORY.getPath());
            }
        }
    }

}

