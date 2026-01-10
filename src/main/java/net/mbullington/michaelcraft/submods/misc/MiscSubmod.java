package net.mbullington.michaelcraft.submods.misc;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submod.Submod;
import net.mbullington.michaelcraft.submods.misc.block.BlockChorusElevator;
import net.mbullington.michaelcraft.submods.misc.block.BlockHazard;
import net.mbullington.michaelcraft.submods.misc.item.ItemDebugSword;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.registries.IForgeRegistry;

/**
 * Miscellaneous items and features.
 */
public class MiscSubmod extends Submod {

    // Debug sword: 30x diamond sword damage (diamond = 7, so 210 attack damage)
    // Tool material: harvest level, durability, efficiency, damage, enchantability
    public static final Item.ToolMaterial DEBUG_MATERIAL = EnumHelper.addToolMaterial(
            "DEBUG", 3, 9999, 8.0f, 206.0f, 30);

    public static final ItemDebugSword DEBUG_SWORD = (ItemDebugSword) new ItemDebugSword(DEBUG_MATERIAL)
            .setRegistryName(Reference.MOD_ID, "debug_sword")
            .setTranslationKey(Reference.MOD_ID + ".debug_sword")
            .setCreativeTab(CreativeTabs.COMBAT);

    // Hazard block - decorative block with hazard stripes
    public static final BlockHazard HAZARD_BLOCK = new BlockHazard();
    public static final ItemBlock HAZARD_ITEM = (ItemBlock) new ItemBlock(HAZARD_BLOCK)
            .setRegistryName(Reference.MOD_ID, "hazard")
            .setTranslationKey(Reference.MOD_ID + ".hazard");

    // Chorus Elevator - teleports players vertically
    public static final BlockChorusElevator CHORUS_ELEVATOR_BLOCK = new BlockChorusElevator();
    public static final ItemBlock CHORUS_ELEVATOR_ITEM = (ItemBlock) new ItemBlock(CHORUS_ELEVATOR_BLOCK)
            .setRegistryName(Reference.MOD_ID, "chorus_elevator")
            .setTranslationKey(Reference.MOD_ID + ".chorus_elevator");

    @Override
    public String getId() {
        return "misc";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Michaelcraft.LOGGER.info("Misc submod initialized");
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new ChorusElevatorHandler());
    }

    @SubscribeEvent
    public void registerBlocks(RegistryEvent.Register<Block> event) {
        IForgeRegistry<Block> registry = event.getRegistry();
        registry.register(HAZARD_BLOCK);
        registry.register(CHORUS_ELEVATOR_BLOCK);
        Michaelcraft.LOGGER.info("Registered misc blocks");
    }

    @SubscribeEvent
    public void registerItems(RegistryEvent.Register<Item> event) {
        IForgeRegistry<Item> registry = event.getRegistry();
        registry.register(DEBUG_SWORD);
        registry.register(HAZARD_ITEM);
        registry.register(CHORUS_ELEVATOR_ITEM);
        Michaelcraft.LOGGER.info("Registered misc items");
    }

    @SideOnly(Side.CLIENT)
    @SubscribeEvent
    public void registerModels(ModelRegistryEvent event) {
        ModelLoader.setCustomModelResourceLocation(DEBUG_SWORD, 0,
                new ModelResourceLocation(DEBUG_SWORD.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(HAZARD_ITEM, 0,
                new ModelResourceLocation(HAZARD_ITEM.getRegistryName(), "inventory"));
        ModelLoader.setCustomModelResourceLocation(CHORUS_ELEVATOR_ITEM, 0,
                new ModelResourceLocation(CHORUS_ELEVATOR_ITEM.getRegistryName(), "inventory"));
    }

}
