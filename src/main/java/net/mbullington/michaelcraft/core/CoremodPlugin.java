package net.mbullington.michaelcraft.core;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin.MCVersion;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin.Name;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin.SortingIndex;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin.TransformerExclusions;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Map;

/**
 * Coremod plugin for Michaelcraft.
 * Enables early class transformation for depth texture support in Framebuffer.
 */
@Name("Michaelcraft Core")
@MCVersion("1.12.2")
@SortingIndex(1001) // Load after Forge but before most mods
@TransformerExclusions({"net.mbullington.michaelcraft.core"})
public class CoremodPlugin implements IFMLLoadingPlugin {

    public static final Logger LOGGER = LogManager.getLogger("Michaelcraft Core");
    public static boolean isDeobfuscated;

    static {
        isDeobfuscated = FMLLaunchHandler.isDeobfuscatedEnvironment();
        LOGGER.info("Michaelcraft Core initializing (deobf: {})", isDeobfuscated);
    }

    @Override
    public String[] getASMTransformerClass() {
        // Use coremod for classes that load too early for Mixin
        LOGGER.info("Registering ASM transformers");
        return new String[] {
            "net.mbullington.michaelcraft.core.FramebufferTransformer",
            "net.mbullington.michaelcraft.core.ItemCompassTransformer"
        };
    }

    @Override
    public String getModContainerClass() {
        return null; // We use the main mod container
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        // No-op
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
