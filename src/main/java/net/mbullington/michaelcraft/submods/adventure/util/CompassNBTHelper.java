package net.mbullington.michaelcraft.submods.adventure.util;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.math.BlockPos;

import javax.annotation.Nullable;

/**
 * Utility class for managing NBT data on magnetized compasses.
 * Tag names match vanilla 1.16+ for potential future compatibility.
 */
public final class CompassNBTHelper {

    // NBT tag names (matching vanilla 1.16+)
    public static final String TAG_LODESTONE_POS = "LodestonePos";
    public static final String TAG_LODESTONE_DIMENSION = "LodestoneDimension";
    public static final String TAG_LODESTONE_TRACKED = "LodestoneTracked";

    private CompassNBTHelper() {
        // Utility class
    }

    /**
     * Check if a compass is magnetized (has Lodestone data).
     */
    public static boolean isMagnetized(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        return nbt != null && nbt.hasKey(TAG_LODESTONE_POS);
    }

    /**
     * Get the stored Lodestone position from a magnetized compass.
     */
    @Nullable
    public static BlockPos getLodestonePos(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null || !nbt.hasKey(TAG_LODESTONE_POS)) {
            return null;
        }
        return NBTUtil.getPosFromTag(nbt.getCompoundTag(TAG_LODESTONE_POS));
    }

    /**
     * Get the dimension ID where the Lodestone is located.
     */
    public static int getLodestoneDimension(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            return 0;
        }
        return nbt.getInteger(TAG_LODESTONE_DIMENSION);
    }

    /**
     * Check if the Lodestone is tracked (still exists).
     */
    public static boolean isLodestoneTracked(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            return true;
        }
        // Default to true if tag doesn't exist
        return !nbt.hasKey(TAG_LODESTONE_TRACKED) || nbt.getBoolean(TAG_LODESTONE_TRACKED);
    }

    /**
     * Magnetize a compass to point to a Lodestone position.
     */
    public static void magnetizeCompass(ItemStack compass, BlockPos pos, int dimension) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            nbt = new NBTTagCompound();
            compass.setTagCompound(nbt);
        }

        nbt.setTag(TAG_LODESTONE_POS, NBTUtil.createPosTag(pos));
        nbt.setInteger(TAG_LODESTONE_DIMENSION, dimension);
        nbt.setBoolean(TAG_LODESTONE_TRACKED, true);
    }

    /**
     * Set whether the Lodestone is tracked (still exists).
     */
    public static void setTracked(ItemStack compass, boolean tracked) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            return;
        }
        nbt.setBoolean(TAG_LODESTONE_TRACKED, tracked);
    }

    /**
     * Remove all Lodestone data from a compass, returning it to normal.
     */
    public static void demagnetizeCompass(ItemStack compass) {
        NBTTagCompound nbt = compass.getTagCompound();
        if (nbt == null) {
            return;
        }
        nbt.removeTag(TAG_LODESTONE_POS);
        nbt.removeTag(TAG_LODESTONE_DIMENSION);
        nbt.removeTag(TAG_LODESTONE_TRACKED);

        // Remove empty NBT compound
        if (nbt.isEmpty()) {
            compass.setTagCompound(null);
        }
    }
}
