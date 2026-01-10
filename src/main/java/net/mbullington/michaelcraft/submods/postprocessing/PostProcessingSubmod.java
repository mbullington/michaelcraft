package net.mbullington.michaelcraft.submods.postprocessing;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.client.postprocess.PostProcessPipeline;
import net.mbullington.michaelcraft.submod.Submod;
import net.mbullington.michaelcraft.submods.postprocessing.client.PostProcessingSettingsHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Post-processing submod - shader-based visual effects.
 *
 * Features:
 * - Bloom/glow effects via custom post-processing
 * - Reinhard-Jodie tonemapping
 * - Depth-based effects (SSAO, edge highlighting)
 * - CMAA anti-aliasing
 */
public class PostProcessingSubmod extends Submod {

    @Override
    public String getId() {
        return "postprocessing";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        Michaelcraft.LOGGER.info("Initializing post-processing system...");
    }

    @Override
    public void init(FMLInitializationEvent event) {
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            initClient();
        }
    }

    private void initClient() {
        // Initialize post-processing pipeline
        PostProcessPipeline pipeline = PostProcessPipeline.getInstance();
        pipeline.init();

        // Register settings GUI handler
        MinecraftForge.EVENT_BUS.register(new PostProcessingSettingsHandler());

        Michaelcraft.LOGGER.info("Post-processing pipeline initialized");
    }

}
