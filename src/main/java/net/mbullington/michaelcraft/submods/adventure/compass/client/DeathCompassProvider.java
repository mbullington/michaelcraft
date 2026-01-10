package net.mbullington.michaelcraft.submods.adventure.compass.client;

import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarker;
import net.mbullington.michaelcraft.submods.adventure.compass.ICompassMarkerProvider;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides a compass marker pointing to the player's last death location.
 * The marker disappears when the player gets within 5 blocks of the death location.
 */
@SideOnly(Side.CLIENT)
public class DeathCompassProvider implements ICompassMarkerProvider {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Reference.MOD_ID, "textures/gui/compass_death.png");
    private static final int COLOR = 0xFFFFFFFF;  // White (no tint)
    private static final double CLEAR_DISTANCE = 5.0;

    // Static death position storage (client-side only)
    private static BlockPos deathPos = null;
    private static int deathDimension = 0;

    /**
     * Set the death position (called from network packet handler).
     */
    public static void setDeathPosition(BlockPos pos, int dimension) {
        deathPos = pos;
        deathDimension = dimension;
    }

    /**
     * Clear the death position marker.
     */
    public static void clearDeathPosition() {
        deathPos = null;
    }

    @Override
    public List<CompassMarker> getCompassMarkers(EntityPlayer player) {
        List<CompassMarker> markers = new ArrayList<>();

        // No death position recorded
        if (deathPos == null) {
            return markers;
        }

        // Only show when holding a compass
        if (!isHoldingCompass(player)) {
            return markers;
        }

        // Only show in the same dimension
        if (player.dimension != deathDimension) {
            return markers;
        }

        // Check if player reached death location
        double distance = player.getDistance(
                deathPos.getX() + 0.5,
                deathPos.getY() + 0.5,
                deathPos.getZ() + 0.5
        );

        if (distance <= CLEAR_DISTANCE) {
            clearDeathPosition();
            return markers;
        }

        float bearing = calculateBearing(player, deathPos);
        markers.add(new CompassMarker(bearing, COLOR, 1.0f, TEXTURE));

        return markers;
    }

    private boolean isHoldingCompass(EntityPlayer player) {
        return player.getHeldItemMainhand().getItem() == Items.COMPASS ||
               player.getHeldItemOffhand().getItem() == Items.COMPASS;
    }

    private float calculateBearing(EntityPlayer player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.posX;
        double dz = target.getZ() + 0.5 - player.posZ;
        // Use -dx because Minecraft's X axis is inverted from standard math convention
        float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
        return ((bearing % 360) + 360) % 360;
    }
}
