package net.mbullington.michaelcraft.submods.nocreepergrief;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * Prevents creeper explosions from destroying blocks.
 * Entities still take damage, only block destruction is prevented.
 */
public class NoCreeperGriefSubmod extends Submod {

    @Override
    public String getId() {
        return "nocreepergrief";
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        Michaelcraft.LOGGER.info("No Creeper Grief enabled - creepers can no longer destroy blocks");
    }

    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getExplosion().getExplosivePlacedBy() instanceof EntityCreeper) {
            // Clear affected blocks but keep entity damage
            event.getAffectedBlocks().clear();
        }
    }

}
