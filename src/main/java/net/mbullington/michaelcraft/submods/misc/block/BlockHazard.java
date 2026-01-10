package net.mbullington.michaelcraft.submods.misc.block;

import net.mbullington.michaelcraft.Reference;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;

/**
 * Hazard block - decorative block with hazard stripes.
 * Has stone brick properties.
 */
public class BlockHazard extends Block {

    public BlockHazard() {
        super(Material.ROCK);
        this.setRegistryName(Reference.MOD_ID, "hazard");
        this.setTranslationKey(Reference.MOD_ID + ".hazard");
        this.setHardness(1.5f);  // Same as stone bricks
        this.setResistance(6.0f);
        this.setHarvestLevel("pickaxe", 0);
        this.setSoundType(SoundType.STONE);
        this.setCreativeTab(CreativeTabs.BUILDING_BLOCKS);
    }

}
