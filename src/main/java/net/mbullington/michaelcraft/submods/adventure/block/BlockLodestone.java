package net.mbullington.michaelcraft.submods.adventure.block;

import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submods.adventure.util.CompassNBTHelper;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Lodestone block - magnetizes compasses to point to this location.
 * Right-click with a compass to store this position in the compass NBT.
 */
public class BlockLodestone extends Block {

    public BlockLodestone() {
        super(Material.ROCK);
        this.setRegistryName(Reference.MOD_ID, "lodestone");
        this.setTranslationKey(Reference.MOD_ID + ".lodestone");
        this.setHardness(3.5f);
        this.setResistance(3.5f);
        this.setHarvestLevel("pickaxe", 2);  // Requires iron pickaxe
        this.setCreativeTab(CreativeTabs.DECORATIONS);
        this.setSoundType(SoundType.STONE);
    }

    @Override
    public boolean onBlockActivated(World world, BlockPos pos, IBlockState state,
                                    EntityPlayer player, EnumHand hand, EnumFacing facing,
                                    float hitX, float hitY, float hitZ) {

        ItemStack held = player.getHeldItem(hand);

        // Check if player is holding a compass
        if (held.getItem() == Items.COMPASS) {
            if (!world.isRemote) {
                // Magnetize the compass to point to this Lodestone
                CompassNBTHelper.magnetizeCompass(held, pos, world.provider.getDimension());

                // Play a chime sound to indicate success
                world.playSound(null, pos, SoundEvents.BLOCK_NOTE_CHIME,
                        SoundCategory.BLOCKS, 1.0f, 1.0f);
            }
            return true;
        }

        return false;
    }
}
