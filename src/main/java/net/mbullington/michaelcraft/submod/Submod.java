package net.mbullington.michaelcraft.submod;

import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

/**
 * Base class for submods. Extend this to create a new submod.
 * Override the lifecycle methods you need.
 */
public abstract class Submod {

    /**
     * @return The unique identifier for this submod (used for logging)
     */
    public abstract String getId();

    /**
     * Called during FMLPreInitializationEvent.
     * Use for: configuration, registering blocks/items/entities, capability registration.
     */
    public void preInit(FMLPreInitializationEvent event) {}

    /**
     * Called during FMLInitializationEvent.
     * Use for: registering recipes, ore dictionary entries, event handlers.
     */
    public void init(FMLInitializationEvent event) {}

    /**
     * Called during FMLPostInitializationEvent.
     * Use for: inter-mod communication, final setup that depends on other mods.
     */
    public void postInit(FMLPostInitializationEvent event) {}

    /**
     * Called during FMLServerStartingEvent.
     * Use for: registering commands.
     */
    public void serverStarting(FMLServerStartingEvent event) {}

}
