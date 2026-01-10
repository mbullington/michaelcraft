package net.mbullington.michaelcraft.submod;

import net.mbullington.michaelcraft.Michaelcraft;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;

import net.mbullington.michaelcraft.submods.adventure.AdventureSubmod;
import net.mbullington.michaelcraft.submods.example.ExampleSubmod;
import net.mbullington.michaelcraft.submods.nocreepergrief.NoCreeperGriefSubmod;
import net.mbullington.michaelcraft.submods.novillages.NoVillagesSubmod;
import net.mbullington.michaelcraft.submods.nowither.NoWitherSubmod;
import net.mbullington.michaelcraft.submods.ping.PingSubmod;
import net.mbullington.michaelcraft.submods.resourcepacks.ResourcePacksSubmod;
import net.mbullington.michaelcraft.submods.postprocessing.PostProcessingSubmod;
import net.mbullington.michaelcraft.submods.betterdragon.BetterDragonSubmod;
import net.mbullington.michaelcraft.submods.misc.MiscSubmod;
import net.mbullington.michaelcraft.submods.modindicator.ModIndicatorSubmod;
import net.mbullington.michaelcraft.submods.scripts.ScriptsSubmod;

import java.util.ArrayList;
import java.util.List;

/**
 * Registry for all submods. Add new submods in the static initializer block.
 */
public final class SubmodRegistry {

    private static final List<Submod> SUBMODS = new ArrayList<>();

    static {
        // Register submods here:
        register(new ExampleSubmod());
        register(new AdventureSubmod());  // Adventure must be before ping so compass registry exists
        register(new ScriptsSubmod());  // Scripts after Adventure so recipes can be registered
        register(new PingSubmod());
        register(new ResourcePacksSubmod());
        register(new NoCreeperGriefSubmod());
        register(new NoVillagesSubmod());
        register(new NoWitherSubmod());
        register(new BetterDragonSubmod());
        register(new PostProcessingSubmod());
        register(new MiscSubmod());
        register(new ModIndicatorSubmod());
    }

    private SubmodRegistry() {}

    public static void register(Submod submod) {
        SUBMODS.add(submod);
        Michaelcraft.LOGGER.info("Registered submod: {}", submod.getId());
    }

    public static void preInit(FMLPreInitializationEvent event) {
        for (Submod submod : SUBMODS) {
            Michaelcraft.LOGGER.debug("PreInit submod: {}", submod.getId());
            submod.preInit(event);
        }
    }

    public static void init(FMLInitializationEvent event) {
        for (Submod submod : SUBMODS) {
            Michaelcraft.LOGGER.debug("Init submod: {}", submod.getId());
            submod.init(event);
        }
    }

    public static void postInit(FMLPostInitializationEvent event) {
        for (Submod submod : SUBMODS) {
            Michaelcraft.LOGGER.debug("PostInit submod: {}", submod.getId());
            submod.postInit(event);
        }
    }

    public static void serverStarting(FMLServerStartingEvent event) {
        for (Submod submod : SUBMODS) {
            Michaelcraft.LOGGER.debug("ServerStarting submod: {}", submod.getId());
            submod.serverStarting(event);
        }
    }

}
