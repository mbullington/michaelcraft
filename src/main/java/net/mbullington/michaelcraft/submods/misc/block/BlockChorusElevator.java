package net.mbullington.michaelcraft.submods.misc.block;

import net.mbullington.michaelcraft.Reference;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/**
 * Chorus Elevator block - teleports players vertically.
 * Jump while standing on it to go up, sneak to go down.
 */
public class BlockChorusElevator extends Block {

    public BlockChorusElevator() {
        super(Material.ROCK);
        this.setRegistryName(Reference.MOD_ID, "chorus_elevator");
        this.setTranslationKey(Reference.MOD_ID + ".chorus_elevator");
        this.setHardness(1.5f);
        this.setResistance(6.0f);
        this.setHarvestLevel("pickaxe", 0);
        this.setSoundType(SoundType.STONE);
        this.setCreativeTab(CreativeTabs.TRANSPORTATION);
    }

}
