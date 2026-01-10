package net.mbullington.michaelcraft.submods.adventure;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submod.Submod;
import net.mbullington.michaelcraft.submods.adventure.block.BlockGravestone;
import net.mbullington.michaelcraft.submods.adventure.block.BlockLodestone;
import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarkerRegistry;
import net.mbullington.michaelcraft.submods.adventure.compass.client.CompassRenderer;
import net.mbullington.michaelcraft.submods.adventure.compass.client.DeathCompassProvider;
import net.mbullington.michaelcraft.submods.adventure.compass.client.LodestoneCompassProvider;
import net.mbullington.michaelcraft.submods.adventure.compass.client.SpawnCompassProvider;
import net.mbullington.michaelcraft.submods.adventure.handler.CompassTooltipHandler;
import net.mbullington.michaelcraft.submods.adventure.handler.PlayerDeathHandler;
import net.mbullington.michaelcraft.submods.adventure.item.ItemRecallIdol;
import net.mbullington.michaelcraft.submods.adventure.network.DeathPositionPacket;
import net.mbullington.michaelcraft.submods.adventure.tileentity.TileEntityGravestone;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.registries.IForgeRegistry;

/**
 * Adventure submod - Contains features that enhance survival gameplay:
 * - Compass HUD (Horizon Zero Dawn-style)
 * - Gravestone (preserves inventory on death)
 * - Recall Idol (teleport to spawn point)
 * - Lodestone (magnetizes compasses)
 */
public class AdventureSubmod extends Submod {

    // Network channel for death position sync
    public static SimpleNetworkWrapper NETWORK;

    // Blocks
    public static final BlockGravestone GRAVESTONE = new BlockGravestone();
    public static final ItemBlock GRAVESTONE_ITEM = (ItemBlock) new ItemBlock(GRAVESTONE)
            .setRegistryName(Reference.MOD_ID, "gravestone")
            .setTranslationKey(Reference.MOD_ID + ".gravestone");

    public static final BlockLodestone LODESTONE = new BlockLodestone();
    public static final ItemBlock LODESTONE_ITEM = (ItemBlock) new ItemBlock(LODESTONE)
            .setRegistryName(Reference.MOD_ID, "lodestone")
            .setTranslationKey(Reference.MOD_ID + ".lodestone");

    // Items
    public static final ItemRecallIdol RECALL_IDOL = new ItemRecallIdol();

    @Override
    public String getId() {
        return "adventure";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);

        // Register tile entity
        GameRegistry.registerTileEntity(
                TileEntityGravestone.class,
                new ResourceLocation(Reference.MOD_ID, "gravestone")
        );

        // Register network channel for death position sync
        NETWORK = NetworkRegistry.INSTANCE.newSimpleChannel(Reference.MOD_ID + ":adventure");
        NETWORK.registerMessage(
                DeathPositionPacket.Handler.class,
                DeathPositionPacket.class,
                0,
                Side.CLIENT
        );

        Michaelcraft.LOGGER.info("Adventure submod pre-initialized");
    }

    @Override
    public void init(FMLInitializationEvent event) {
        // Client-side initialization
        if (FMLCommonHandler.instance().getSide() == Side.CLIENT) {
            initClient();
        }

        // Register death handler for gravestone spawning (works on both sides)
        MinecraftForge.EVENT_BUS.register(new PlayerDeathHandler());

        Michaelcraft.LOGGER.info("Adventure submod ready! Gravestone, Recall Idol, and Lodestone active.");
    }

    @SideOnly(Side.CLIENT)
    private void initClient() {
        // Note: Lodestone compass angle is handled via MixinItemCompass

        // Register compass renderer
        MinecraftForge.EVENT_BUS.register(new CompassRenderer());

        // Register compass marker providers
        CompassMarkerRegistry.register(new SpawnCompassProvider());
        CompassMarkerRegistry.register(new LodestoneCompassProvider());
        CompassMarkerRegistry.register(new DeathCompassProvider());

        // Register compass tooltip handler
        MinecraftForge.EVENT_BUS.register(new CompassTooltipHandler());
    }

    @SubscribeEvent
    public void registerBlocks(RegistryEvent.Register<Block> event) {
        IForgeRegistry<Block> registry = event.getRegistry();
        registry.register(GRAVESTONE);
        registry.register(LODESTONE);
        Michaelcraft.LOGGER.info("Registered adventure blocks");
    }

    @SubscribeEvent
    public void registerItems(RegistryEvent.Register<Item> event) {
        IForgeRegistry<Item> registry = event.getRegistry();
        registry.register(GRAVESTONE_ITEM);
        registry.register(LODESTONE_ITEM);
        registry.register(RECALL_IDOL);
        Michaelcraft.LOGGER.info("Registered adventure items");
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void registerModels(ModelRegistryEvent event) {
        // Gravestone block/item model
        ModelLoader.setCustomModelResourceLocation(GRAVESTONE_ITEM, 0,
                new ModelResourceLocation(GRAVESTONE_ITEM.getRegistryName(), "inventory"));

        // Lodestone block/item model
        ModelLoader.setCustomModelResourceLocation(LODESTONE_ITEM, 0,
                new ModelResourceLocation(LODESTONE_ITEM.getRegistryName(), "inventory"));

        // Recall Idol item model
        ModelLoader.setCustomModelResourceLocation(RECALL_IDOL, 0,
                new ModelResourceLocation(RECALL_IDOL.getRegistryName(), "inventory"));
    }

}
