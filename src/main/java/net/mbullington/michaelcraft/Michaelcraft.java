package net.mbullington.michaelcraft;

import net.mbullington.michaelcraft.submod.SubmodRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(modid = Reference.MOD_ID, name = Reference.MOD_NAME, version = Reference.VERSION)
public class Michaelcraft {

    public static final Logger LOGGER = LogManager.getLogger(Reference.MOD_NAME);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        LOGGER.info("Loading {}...", Reference.MOD_NAME);
        SubmodRegistry.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        SubmodRegistry.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        SubmodRegistry.postInit(event);
        LOGGER.info("{} loaded!", Reference.MOD_NAME);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        SubmodRegistry.serverStarting(event);
    }

}
