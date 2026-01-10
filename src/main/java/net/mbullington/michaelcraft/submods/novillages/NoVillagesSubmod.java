package net.mbullington.michaelcraft.submods.novillages;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.IWorldGenerator;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;

import java.util.Random;

/**
 * Disables village generation and villager spawning.
 * Makes emerald ore spawn like diamond in all biomes with 3-5 drops.
 */
public class NoVillagesSubmod extends Submod {

    @Override
    public String getId() {
        return "novillages";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        // Register early to catch terrain gen events
        MinecraftForge.TERRAIN_GEN_BUS.register(this);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        GameRegistry.registerWorldGenerator(new EmeraldOreGenerator(), 100);
        Michaelcraft.LOGGER.info("No Villages enabled - villages disabled, emerald ore now spawns like diamond");
    }

    /**
     * Disable village generation by replacing the generator with a dummy.
     * Uses LOWEST priority to run after all other handlers.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onInitMapGen(InitMapGenEvent event) {
        if (event.getType() == InitMapGenEvent.EventType.VILLAGE) {
            // Replace with empty village generator
            event.setNewGen(new MapGenVillage() {
                @Override
                protected boolean canSpawnStructureAtCoords(int chunkX, int chunkZ) {
                    return false;
                }
            });
        }
    }

    /**
     * Prevent villagers from joining the world (catches spawn eggs, commands, natural spawns).
     */
    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event.getEntity() instanceof EntityVillager) {
            event.setCanceled(true);
        }
    }

    /**
     * Cancel vanilla emerald ore generation.
     */
    @SubscribeEvent
    public void onOreGen(OreGenEvent.GenerateMinable event) {
        if (event.getType() == OreGenEvent.GenerateMinable.EventType.EMERALD) {
            event.setResult(Event.Result.DENY);
        }
    }

    /**
     * Override emerald ore drops to give 3-5 emeralds (like lapis).
     */
    @SubscribeEvent
    public void onBlockHarvest(BlockEvent.HarvestDropsEvent event) {
        IBlockState state = event.getState();
        if (state.getBlock() == Blocks.EMERALD_ORE && !event.isSilkTouching()) {
            event.getDrops().clear();

            // Base drop: 3-5 emeralds
            Random rand = event.getWorld().rand;
            int baseCount = 3 + rand.nextInt(3); // 3, 4, or 5

            // Apply fortune bonus (same formula as lapis)
            int fortuneLevel = event.getFortuneLevel();
            if (fortuneLevel > 0) {
                int bonus = rand.nextInt(fortuneLevel + 2) - 1;
                if (bonus < 0) bonus = 0;
                baseCount *= (bonus + 1);
            }

            event.getDrops().add(new ItemStack(Items.EMERALD, baseCount));
        }
    }

    /**
     * Custom emerald ore generator - spawns like diamond in all biomes.
     */
    private static class EmeraldOreGenerator implements IWorldGenerator {

        private final WorldGenMinable emeraldGen;

        public EmeraldOreGenerator() {
            // Vein size 4-8, we'll use 6 as average (similar to diamond's 7-8)
            this.emeraldGen = new WorldGenMinable(
                    Blocks.EMERALD_ORE.getDefaultState(),
                    6  // vein size
            );
        }

        @Override
        public void generate(Random random, int chunkX, int chunkZ, World world,
                             IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
            // Only generate in overworld
            if (world.provider.getDimension() != 0) return;

            // Generate 1 vein per chunk (same as diamond)
            // Y level 5-16 (diamond is 5-16)
            int x = chunkX * 16 + random.nextInt(16);
            int y = 5 + random.nextInt(12); // 5 to 16
            int z = chunkZ * 16 + random.nextInt(16);

            emeraldGen.generate(world, random, new BlockPos(x, y, z));
        }
    }

}
