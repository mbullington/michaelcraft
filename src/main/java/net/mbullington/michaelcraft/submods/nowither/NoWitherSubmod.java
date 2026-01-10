package net.mbullington.michaelcraft.submods.nowither;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.minecraft.entity.boss.EntityWither;
import net.minecraft.entity.monster.EntityWitherSkeleton;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Removes the Wither boss and Wither Skeletons from the game.
 * Nether Star recipe should be added separately.
 */
public class NoWitherSubmod extends Submod {

    @Override
    public String getId() {
        return "nowither";
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Michaelcraft.LOGGER.info("No Wither enabled - Wither and Wither Skeletons disabled");
    }

    /**
     * Prevent Wither and Wither Skeletons from joining the world
     * (catches spawn eggs, commands, natural spawns, and summoning).
     */
    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event.getEntity() instanceof EntityWither ||
            event.getEntity() instanceof EntityWitherSkeleton) {
            event.setCanceled(true);
        }
    }

}
