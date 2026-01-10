package net.mbullington.michaelcraft.submods.resourcepacks;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.mbullington.michaelcraft.submods.resourcepacks.client.ResourcePacksManager;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.relauncher.Side;

/**
 * Resource packs submod - Paxi-style forced resource pack loading.
 *
 * Place resource packs in config/michaelcraft/resourcepacks/
 * Configure load order in config/michaelcraft/resourcepack_load_order.json
 *
 * Supports:
 * - .zip files
 * - Folders with pack.mcmeta
 * - Explicit load ordering via JSON
 *
 * Packs are always enabled and cannot be disabled by users.
 */
public class ResourcePacksSubmod extends Submod {

    @Override
    public String getId() {
        return "resourcepacks";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        ResourcePacksPaths.init(event.getModConfigurationDirectory());
        Michaelcraft.LOGGER.info("Resource packs directory: {}",
                ResourcePacksPaths.RESOURCE_PACK_DIRECTORY.getPath());
    }

    @Override
    public void init(FMLInitializationEvent event) {
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            initClient();
        }
    }

    private void initClient() {
        ResourcePacksManager.getInstance().initialize();
        Michaelcraft.LOGGER.info("Resource packs submod initialized");
    }

}
