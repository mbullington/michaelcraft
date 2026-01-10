package net.mbullington.michaelcraft.submods.adventure.block;

import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submods.adventure.tileentity.TileEntityGravestone;
import net.mbullington.michaelcraft.submods.adventure.util.PositionedItemStack;
import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * Gravestone block that spawns on player death and stores their inventory.
 * Glows when being mined and drops all items when broken.
 */
public class BlockGravestone extends Block implements ITileEntityProvider {

    public static final PropertyBool LIT = PropertyBool.create("lit");

    private static final AxisAlignedBB BOUNDS = new AxisAlignedBB(
            3.0 / 16.0, 0.0 / 16.0, 5.0 / 16.0,
            13.0 / 16.0, 11.0 / 16.0, 11.0 / 16.0
    );

    public BlockGravestone() {
        super(Material.ROCK);
        this.setRegistryName(Reference.MOD_ID, "gravestone");
        this.setTranslationKey(Reference.MOD_ID + ".gravestone");
        this.setHardness(3.0f);
        this.setResistance(6.0f);
        this.setHarvestLevel("pickaxe", 1);
        this.setCreativeTab(CreativeTabs.DECORATIONS);
        this.setDefaultState(this.blockState.getBaseState().withProperty(LIT, false));
        this.setTickRandomly(true);
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new BlockStateContainer(this, LIT);
    }

    @Override
    public IBlockState getStateFromMeta(int meta) {
        return this.getDefaultState().withProperty(LIT, meta == 1);
    }

    @Override
    public int getMetaFromState(IBlockState state) {
        return state.getValue(LIT) ? 1 : 0;
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess source, BlockPos pos) {
        return BOUNDS;
    }

    @Nullable
    @Override
    public AxisAlignedBB getCollisionBoundingBox(IBlockState blockState, IBlockAccess worldIn, BlockPos pos) {
        return BOUNDS;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public int getLightValue(IBlockState state) {
        return state.getValue(LIT) ? 14 : 0;
    }

    @Override
    public void randomTick(World worldIn, BlockPos pos, IBlockState state, Random random) {
        if (state.getValue(LIT)) {
            worldIn.setBlockState(pos, state.withProperty(LIT, false), 3);
        }
    }

    @Override
    public void onBlockClicked(World worldIn, BlockPos pos, EntityPlayer playerIn) {
        IBlockState state = worldIn.getBlockState(pos);
        if (!state.getValue(LIT)) {
            worldIn.setBlockState(pos, state.withProperty(LIT, true), 3);
        }
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos, IBlockState state, int fortune) {
        // Don't drop the block itself - contents dropped in breakBlock
    }

    @Override
    @Nullable
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return null;
    }

    @Override
    public void breakBlock(World worldIn, BlockPos pos, IBlockState state) {
        TileEntity te = worldIn.getTileEntity(pos);
        if (te instanceof TileEntityGravestone) {
            TileEntityGravestone gravestone = (TileEntityGravestone) te;
            boolean hasItems = false;
            for (PositionedItemStack pis : gravestone.getInventory()) {
                if (!pis.isEmpty()) {
                    hasItems = true;
                    EntityItem entityItem = new EntityItem(worldIn,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            pis.getStack());
                    entityItem.setDefaultPickupDelay();
                    entityItem.motionX = worldIn.rand.nextGaussian() * 0.05;
                    entityItem.motionY = worldIn.rand.nextGaussian() * 0.05 + 0.2;
                    entityItem.motionZ = worldIn.rand.nextGaussian() * 0.05;
                    worldIn.spawnEntity(entityItem);
                }
            }
            // Apply slowness and weakness to nearby players when gravestone with items is broken
            if (hasItems && !worldIn.isRemote) {
                AxisAlignedBB effectArea = new AxisAlignedBB(pos).grow(5.0);
                for (EntityPlayer player : worldIn.getEntitiesWithinAABB(EntityPlayer.class, effectArea)) {
                    // 30 seconds = 600 ticks, amplifier 0 = level I
                    player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 600, 0));
                    player.addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 600, 0));
                }
            }
        }
        super.breakBlock(worldIn, pos, state);
    }

    @Nullable
    @Override
    public TileEntity createNewTileEntity(World worldIn, int meta) {
        return new TileEntityGravestone();
    }

}
