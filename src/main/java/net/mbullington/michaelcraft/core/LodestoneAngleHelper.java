package net.mbullington.michaelcraft.core;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.lang.reflect.Method;

/**
 * Helper class called by the ItemCompassTransformer to calculate angle for magnetized compasses.
 * This class is in the core package so it can be referenced by the coremod transformer.
 */
public final class LodestoneAngleHelper {

    // NBT tag names (must match CompassNBTHelper)
    private static final String TAG_LODESTONE_POS = "LodestonePos";
    private static final String TAG_LODESTONE_DIMENSION = "LodestoneDimension";
    private static final String TAG_LODESTONE_TRACKED = "LodestoneTracked";

    // Cached reflection for wobble method
    private static Method wobbleMethod;
    private static boolean wobbleMethodLookedUp = false;

    private LodestoneAngleHelper() {}

    /**
     * Calculate the compass angle for a potentially magnetized compass.
     * Returns Float.NaN if the compass is not magnetized (signals to use vanilla behavior).
     *
     * @param propertyGetter The anonymous IItemPropertyGetter instance (for wobble state)
     * @param stack The compass ItemStack
     * @param worldIn The world (may be null)
     * @param entityIn The entity holding the compass (may be null)
     * @return The calculated angle, or Float.NaN if vanilla should handle it
     */
    public static float calculateAngle(Object propertyGetter, ItemStack stack,
                                        @Nullable World worldIn, @Nullable EntityLivingBase entityIn) {
        // Check if compass is magnetized
        if (!isMagnetized(stack)) {
            return Float.NaN; // Let vanilla handle non-magnetized compasses
        }

        // Null checks (same as vanilla)
        if (entityIn == null && !stack.isOnItemFrame()) {
            return 0.0F;
        }

        boolean flag = entityIn != null;
        Entity entity = flag ? entityIn : stack.getItemFrame();

        if (worldIn == null) {
            worldIn = entity.world;
        }

        BlockPos lodestonePos = getLodestonePos(stack);
        int lodestoneDim = getLodestoneDimension(stack);
        boolean tracked = isLodestoneTracked(stack);

        double d0;

        // Point to Lodestone if in same dimension and Lodestone still exists
        if (lodestonePos != null && worldIn.provider.getDimension() == lodestoneDim && tracked) {
            double d1 = flag ? (double) entity.rotationYaw : getFrameRotation((EntityItemFrame) entity);
            d1 = MathHelper.positiveModulo(d1 / 360.0D, 1.0D);
            double d2 = Math.atan2((double) lodestonePos.getZ() - entity.posZ,
                                   (double) lodestonePos.getX() - entity.posX) / (Math.PI * 2D);
            d0 = 0.5D - (d1 - 0.25D - d2);
        } else {
            // Lodestone missing or wrong dimension - spin randomly
            d0 = Math.random();
        }

        // Apply wobble animation if held by entity (not in item frame)
        if (flag) {
            d0 = wobble(propertyGetter, worldIn, d0);
        }

        return MathHelper.positiveModulo((float) d0, 1.0F);
    }

    /**
     * Check if a compass is magnetized (has Lodestone data).
     */
    private static boolean isMagnetized(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        return nbt != null && nbt.hasKey(TAG_LODESTONE_POS);
    }

    /**
     * Get the stored Lodestone position from a magnetized compass.
     */
    @Nullable
    private static BlockPos getLodestonePos(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null || !nbt.hasKey(TAG_LODESTONE_POS)) {
            return null;
        }
        return NBTUtil.getPosFromTag(nbt.getCompoundTag(TAG_LODESTONE_POS));
    }

    /**
     * Get the dimension ID where the Lodestone is located.
     */
    private static int getLodestoneDimension(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            return 0;
        }
        return nbt.getInteger(TAG_LODESTONE_DIMENSION);
    }

    /**
     * Check if the Lodestone is tracked (still exists).
     */
    private static boolean isLodestoneTracked(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            return true;
        }
        return !nbt.hasKey(TAG_LODESTONE_TRACKED) || nbt.getBoolean(TAG_LODESTONE_TRACKED);
    }

    /**
     * Calculate rotation for compass in item frame.
     */
    private static double getFrameRotation(EntityItemFrame frame) {
        return (double) MathHelper.wrapDegrees(180 + frame.facingDirection.getHorizontalIndex() * 90);
    }

    /**
     * Call the wobble method on the anonymous class via reflection.
     * This smooths out the compass animation.
     */
    private static double wobble(Object propertyGetter, World world, double target) {
        try {
            if (!wobbleMethodLookedUp) {
                wobbleMethodLookedUp = true;
                // Find the wobble method - it's private in the anonymous class
                for (Method m : propertyGetter.getClass().getDeclaredMethods()) {
                    if (m.getParameterCount() == 2 &&
                        m.getParameterTypes()[0] == World.class &&
                        m.getParameterTypes()[1] == double.class &&
                        m.getReturnType() == double.class) {
                        m.setAccessible(true);
                        wobbleMethod = m;
                        break;
                    }
                }
            }

            if (wobbleMethod != null) {
                return (double) wobbleMethod.invoke(propertyGetter, world, target);
            }
        } catch (Exception e) {
            // If reflection fails, just return the target without wobble
            CoremodPlugin.LOGGER.debug("Failed to call wobble method: {}", e.getMessage());
        }

        return target;
    }
}
