package net.mbullington.michaelcraft.submods.resourcepacks.client;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submods.resourcepacks.loader.PackLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.lang.reflect.Field;
import java.util.List;

/**
 * Manages loading and injection of Paxi-style resource packs.
 *
 * Packs are injected into FMLClientHandler.resourcePackList, which means:
 * - They are always loaded before user-selected packs
 * - They are not visible in the resource pack GUI
 * - They cannot be disabled by users
 */
@SideOnly(Side.CLIENT)
public class ResourcePacksManager {

    private static ResourcePacksManager INSTANCE;

    private final PackLoader packLoader;
    private boolean initialized = false;

    public static ResourcePacksManager getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new ResourcePacksManager();
        }
        return INSTANCE;
    }

    private ResourcePacksManager() {
        this.packLoader = new PackLoader();
    }

    /**
     * Initialize and inject resource packs.
     * Should be called during FMLInitializationEvent on client side.
     */
    public void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;

        // Load packs from config directory
        packLoader.loadPacks();

        if (!packLoader.hasPacks()) {
            Michaelcraft.LOGGER.debug("No Paxi-style resource packs to load");
            return;
        }

        // Inject packs into FMLClientHandler.resourcePackList
        injectPacks();

        // Trigger resource reload
        triggerResourceReload();
    }

    @SuppressWarnings("unchecked")
    private void injectPacks() {
        List<IResourcePack> packs = packLoader.getLoadedPacks();

        // FMLClientHandler.getResourcePackList() returns an unmodifiable view,
        // so we need to access the underlying mutable list via reflection
        try {
            Field resourcePackListField = FMLClientHandler.class.getDeclaredField("resourcePackList");
            resourcePackListField.setAccessible(true);
            List<IResourcePack> fmlPackList = (List<IResourcePack>) resourcePackListField.get(FMLClientHandler.instance());

            for (IResourcePack pack : packs) {
                if (!fmlPackList.contains(pack)) {
                    fmlPackList.add(pack);
                    Michaelcraft.LOGGER.info("Injected resource pack: {}", pack.getPackName());
                }
            }
        } catch (NoSuchFieldException | IllegalAccessException e) {
            Michaelcraft.LOGGER.error("Failed to inject resource packs via reflection", e);
        }
    }

    private void triggerResourceReload() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null) {
            Michaelcraft.LOGGER.info("Triggering resource reload for {} pack(s)...",
                    packLoader.getLoadedPacks().size());
            mc.refreshResources();
        }
    }

    /**
     * Get the pack loader for external access.
     */
    public PackLoader getPackLoader() {
        return packLoader;
    }

    /**
     * Check if the manager has been initialized.
     */
    public boolean isInitialized() {
        return initialized;
    }

}
