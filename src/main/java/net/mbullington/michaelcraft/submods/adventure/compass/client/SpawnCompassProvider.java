package net.mbullington.michaelcraft.submods.adventure.compass.client;

import net.mbullington.michaelcraft.Reference;
import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarker;
import net.mbullington.michaelcraft.submods.adventure.compass.ICompassMarkerProvider;
import net.mbullington.michaelcraft.submods.adventure.util.CompassNBTHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides a compass marker pointing to the player's spawn point (bed or world spawn).
 */
@SideOnly(Side.CLIENT)
public class SpawnCompassProvider implements ICompassMarkerProvider {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Reference.MOD_ID, "textures/gui/compass_spawn.png");
    private static final int COLOR = 0xFFFFFFFF;  // White (no tint)

    @Override
    public List<CompassMarker> getCompassMarkers(EntityPlayer player) {
        List<CompassMarker> markers = new ArrayList<>();

        // Only show when holding a non-magnetized compass
        if (!isHoldingNonMagnetizedCompass(player)) {
            return markers;
        }

        BlockPos spawnPos = getSpawnPoint(player);
        if (spawnPos == null) {
            return markers;
        }

        float bearing = calculateBearing(player, spawnPos);
        markers.add(new CompassMarker(bearing, COLOR, 1.0f, TEXTURE));

        return markers;
    }

    private boolean isHoldingNonMagnetizedCompass(EntityPlayer player) {
        ItemStack mainHand = player.getHeldItemMainhand();
        ItemStack offHand = player.getHeldItemOffhand();

        // Check main hand - must be compass and NOT magnetized
        if (mainHand.getItem() == Items.COMPASS && !CompassNBTHelper.isMagnetized(mainHand)) {
            return true;
        }
        // Check off hand - must be compass and NOT magnetized
        if (offHand.getItem() == Items.COMPASS && !CompassNBTHelper.isMagnetized(offHand)) {
            return true;
        }
        return false;
    }

    private BlockPos getSpawnPoint(EntityPlayer player) {
        // Check for bed spawn in current dimension
        BlockPos bedPos = player.getBedLocation(player.dimension);
        if (bedPos != null) {
            return bedPos;
        }

        // Fall back to world spawn (only available in overworld)
        if (player.dimension == 0) {
            return player.world.getSpawnPoint();
        }

        return null;
    }

    private float calculateBearing(EntityPlayer player, BlockPos target) {
        double dx = target.getX() + 0.5 - player.posX;
        double dz = target.getZ() + 0.5 - player.posZ;
        // Use -dx because Minecraft's X axis is inverted from standard math convention
        float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
        return ((bearing % 360) + 360) % 360;
    }
}
