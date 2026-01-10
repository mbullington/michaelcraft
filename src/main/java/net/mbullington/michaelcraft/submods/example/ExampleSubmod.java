package net.mbullington.michaelcraft.submods.example;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.submod.Submod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;

/**
 * Example submod demonstrating the submod pattern.
 * Delete this once you have real submods.
 */
public class ExampleSubmod extends Submod {

    @Override
    public String getId() {
        return "example";
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        Michaelcraft.LOGGER.info("Example submod loaded!");
    }

}
