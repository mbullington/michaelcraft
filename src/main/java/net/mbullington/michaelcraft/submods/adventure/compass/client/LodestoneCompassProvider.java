package net.mbullington.michaelcraft.submods.adventure.compass.client;

import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submods.adventure.AdventureSubmod;
import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarker;
import net.mbullington.michaelcraft.submods.adventure.compass.ICompassMarkerProvider;
import net.mbullington.michaelcraft.submods.adventure.util.CompassNBTHelper;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides a compass marker pointing to the Lodestone position stored in a magnetized compass.
 */
@SideOnly(Side.CLIENT)
public class LodestoneCompassProvider implements ICompassMarkerProvider {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Reference.MOD_ID, "textures/gui/compass_lodestone.png");
    private static final int COLOR = 0xFFFFFFFF;  // White (no tint)

    // Cache for Lodestone existence check
    private BlockPos lastCheckedPos = null;
    private int lastCheckedDim = 0;
    private boolean lastTrackedState = true;
    private long lastCheckTime = 0;
    private static final long CHECK_INTERVAL_MS = 1000;  // 1 second

    @Override
    public List<CompassMarker> getCompassMarkers(EntityPlayer player) {
        List<CompassMarker> markers = new ArrayList<>();

        // Check both hands for magnetized compass
        ItemStack mainHand = player.getHeldItemMainhand();
        ItemStack offHand = player.getHeldItemOffhand();

        ItemStack compass = null;
        if (mainHand.getItem() == Items.COMPASS && CompassNBTHelper.isMagnetized(mainHand)) {
            compass = mainHand;
        } else if (offHand.getItem() == Items.COMPASS && CompassNBTHelper.isMagnetized(offHand)) {
            compass = offHand;
        }

        if (compass == null) {
            return markers;
        }

        int lodestoneDim = CompassNBTHelper.getLodestoneDimension(compass);
        if (lodestoneDim != player.dimension) {
            // Wrong dimension - show spinning marker
            float randomBearing = (float) ((System.currentTimeMillis() / 50.0) % 360);
            markers.add(new CompassMarker(randomBearing, COLOR, 0.5f, TEXTURE));
            return markers;
        }

        BlockPos lodestonePos = CompassNBTHelper.getLodestonePos(compass);
        if (lodestonePos == null) {
            return markers;
        }

        // Check if Lodestone still exists (periodic)
        boolean tracked = checkLodestoneExists(player.world, lodestonePos, compass);

        // Calculate bearing
        float bearing = calculateBearing(player, lodestonePos);

        // If not tracked (Lodestone destroyed), show wobbling marker
        float alpha = tracked ? 1.0f : 0.5f;
        if (!tracked) {
            // Add wobble effect for "lost" compass
            bearing += (float) (Math.sin(System.currentTimeMillis() / 100.0) * 30);
        }

        markers.add(new CompassMarker(bearing, COLOR, alpha, TEXTURE));
        return markers;
    }

    private boolean checkLodestoneExists(World world, BlockPos pos, ItemStack compass) {
        long now = System.currentTimeMillis();

        // Use cached result if within check interval
        if (pos.equals(lastCheckedPos) && (now - lastCheckTime) < CHECK_INTERVAL_MS) {
            return lastTrackedState;
        }

        lastCheckedPos = pos;
        lastCheckTime = now;

        // If chunk is not loaded, assume Lodestone still exists
        if (!world.isBlockLoaded(pos)) {
            lastTrackedState = true;
            return true;
        }

        // Check if block is still a Lodestone
        IBlockState state = world.getBlockState(pos);
        boolean exists = state.getBlock() == AdventureSubmod.LODESTONE;

        lastTrackedState = exists;

        // Update compass NBT if state changed (only if currently marked as tracked)
        if (!exists && CompassNBTHelper.isLodestoneTracked(compass)) {
            CompassNBTHelper.setTracked(compass, false);
        }

        return exists;
    }

    private float calculateBearing(EntityPlayer player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.posX;
        double dz = target.getZ() + 0.5 - player.posZ;
        // Use -dx because Minecraft's X axis is inverted from standard math convention
        float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
        return ((bearing % 360) + 360) % 360;
    }
}
