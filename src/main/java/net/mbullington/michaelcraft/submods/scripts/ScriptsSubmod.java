package net.mbullington.michaelcraft.submods.scripts;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.mbullington.michaelcraft.submods.scripts.api.JEIAPI;
import net.mbullington.michaelcraft.submods.scripts.command.ScriptsHandCommand;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Scripts submod - JavaScript-based recipe manipulation similar to CraftTweaker2.
 *
 * Place JavaScript files in .minecraft/scripts/*.js
 * 
 * Scripts are executed during mod construction (via ScriptsRegistrationHandler)
 * so that recipe operations are queued before the recipe registry event fires.
 * 
 * JEI operations are applied after JEI finishes initializing.
 */
public class ScriptsSubmod extends Submod {

    private boolean jeiOperationsApplied = false;
    private int retryCount = 0;

    @Override
    public String getId() {
        return "scripts";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        // Scripts are already loaded by ScriptsRegistrationHandler during static initialization
        // Just set up paths for reference
        ScriptsPaths.init(event.getModConfigurationDirectory());
        Michaelcraft.LOGGER.info("Scripts directory: {}", ScriptsPaths.SCRIPTS_DIRECTORY.getPath());
        
        // Copy example files if needed
        copyExampleFiles();
    }

    @Override
    public void init(FMLInitializationEvent event) {
        // Register client tick handler for JEI operations
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            MinecraftForge.EVENT_BUS.register(this);
        }
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        // JEI operations will be applied via client tick event after JEI is ready
    }

    @Override
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new ScriptsHandCommand());
        Michaelcraft.LOGGER.info("Registered /scripts command");
    }

    /**
     * Apply JEI operations on first client tick after postInit.
     * This ensures JEI is fully initialized before we try to hide items.
     */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        if (!jeiOperationsApplied) {
            boolean success = JEIAPI.applyPendingHides();
            if (success) {
                jeiOperationsApplied = true;
                MinecraftForge.EVENT_BUS.unregister(this);
            } else {
                retryCount++;
                if (retryCount > 100) { // 5 seconds
                    Michaelcraft.LOGGER.warn("JEI operations not applied after 100 ticks, giving up");
                    jeiOperationsApplied = true;
                    MinecraftForge.EVENT_BUS.unregister(this);
                }
            }
        }
    }

    /**
     * Copy example files to the scripts directory if they don't exist.
     */
    private void copyExampleFiles() {
        try {
            // Copy example.js
            java.io.File exampleFile = new java.io.File(ScriptsPaths.SCRIPTS_DIRECTORY, "example.js");
            if (!exampleFile.exists()) {
                try (java.io.InputStream is = getClass().getResourceAsStream("/example.js")) {
                    if (is != null) {
                        java.nio.file.Files.copy(is, exampleFile.toPath());
                        Michaelcraft.LOGGER.info("Created example script: {}", exampleFile.getName());
                    }
                }
            }

            // Copy TypeScript definitions
            java.io.File dtsFile = new java.io.File(ScriptsPaths.SCRIPTS_DIRECTORY, "scripts-api.d.ts");
            if (!dtsFile.exists()) {
                try (java.io.InputStream is = getClass().getResourceAsStream("/scripts-api.d.ts")) {
                    if (is != null) {
                        java.nio.file.Files.copy(is, dtsFile.toPath());
                        Michaelcraft.LOGGER.info("Created TypeScript definitions: {}", dtsFile.getName());
                    }
                }
            }
        } catch (Exception e) {
            Michaelcraft.LOGGER.warn("Failed to copy example files: {}", e.getMessage());
        }
    }
}
