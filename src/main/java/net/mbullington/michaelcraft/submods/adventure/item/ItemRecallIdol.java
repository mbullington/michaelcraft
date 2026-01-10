package net.mbullington.michaelcraft.submods.adventure.item;

import net.mbullington.michaelcraft.Reference;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Recall Idol - Consumable item that teleports player to their spawn point.
 * Costs 50% of current XP levels.
 * Falls back to world spawn if no bed spawn is set.
 */
public class ItemRecallIdol extends Item {

    public ItemRecallIdol() {
        super();
        this.setRegistryName(Reference.MOD_ID, "recall_idol");
        this.setTranslationKey(Reference.MOD_ID + ".recall_idol");
        this.setMaxStackSize(16);
        this.setCreativeTab(CreativeTabs.MISC);
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.EAT;  // Eating animation/sound
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 15;  // ~0.75 seconds
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World worldIn, EntityPlayer playerIn, EnumHand handIn) {
        ItemStack stack = playerIn.getHeldItem(handIn);

        if (!isPlayerEligible(playerIn)) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }

        // Play start sound
        worldIn.playSound(null, playerIn.posX, playerIn.posY, playerIn.posZ,
                SoundEvents.ENTITY_ENDERPEARL_THROW, SoundCategory.PLAYERS, 1.0f, 1.0f);

        playerIn.setActiveHand(handIn);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack stack, World worldIn, EntityLivingBase entityLiving) {
        if (!(entityLiving instanceof EntityPlayer)) {
            return stack;
        }

        EntityPlayer player = (EntityPlayer) entityLiving;

        // Teleport on server side
        if (!worldIn.isRemote && player instanceof EntityPlayerMP) {
            teleportIfEligible((EntityPlayerMP) player);
        }

        // Consume item (unless creative)
        if (!player.isCreative()) {
            stack.shrink(1);
        }

        return stack;
    }

    /**
     * Check if player can use the Recall Idol.
     */
    private boolean isPlayerEligible(EntityPlayer player) {
        World world = player.world;

        // Must be in a dimension that supports beds/respawning
        if (!world.provider.canRespawnHere()) {
            return false;
        }

        // Must not be sleeping
        if (player.isPlayerSleeping()) {
            return false;
        }

        // No XP requirement - just halves whatever you have (even 0)
        // Spawn point always available (falls back to world spawn)

        return true;
    }

    /**
     * Teleport the player to their spawn point.
     */
    private void teleportIfEligible(EntityPlayerMP player) {
        BlockPos spawnPos = getSpawnPoint(player);
        if (spawnPos == null) {
            return;
        }

        // Remove half of XP levels
        int levelsToRemove = player.experienceLevel / 2;
        player.addExperienceLevel(-levelsToRemove);

        // Dismount from any vehicle
        player.dismountRidingEntity();

        // Teleport to spawn point (add 0.5 to center on block)
        player.setPositionAndUpdate(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5);

        // Play arrival sound
        player.world.playSound(null, spawnPos.getX(), spawnPos.getY(), spawnPos.getZ(),
                SoundEvents.ENTITY_ENDERMEN_TELEPORT, SoundCategory.PLAYERS, 1.0f, 1.0f);
    }

    /**
     * Get the player's spawn point (bed location or world spawn).
     */
    private BlockPos getSpawnPoint(EntityPlayer player) {
        World world = player.world;

        // Get bed spawn location first
        BlockPos bedPos = player.getBedLocation(player.dimension);
        if (bedPos != null) {
            // Verify the bed still exists and is usable
            BlockPos safeBedPos = EntityPlayer.getBedSpawnLocation(world, bedPos, player.isSpawnForced(player.dimension));
            if (safeBedPos != null) {
                return safeBedPos;
            }
        }

        // Fall back to world spawn point - find safe surface position
        BlockPos worldSpawn = world.getSpawnPoint();
        return world.getTopSolidOrLiquidBlock(worldSpawn);
    }

}
