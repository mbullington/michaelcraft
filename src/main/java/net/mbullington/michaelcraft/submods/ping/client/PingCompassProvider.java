package net.mbullington.michaelcraft.submods.ping.client;

import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarker;
import net.mbullington.michaelcraft.submods.adventure.compass.ICompassMarkerProvider;
import net.mbullington.michaelcraft.submods.ping.PingData;
import net.mbullington.michaelcraft.submods.ping.PingManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.ArrayList;
import java.util.List;

/**
 * Provides ping markers to the compass HUD.
 */
@SideOnly(Side.CLIENT)
public class PingCompassProvider implements ICompassMarkerProvider {

    // Ping marker color (red-orange to match the 3D ping marker)
    private static final int PING_COLOR = 0xFFFF4444;

    @Override
    public List<CompassMarker> getCompassMarkers(EntityPlayer player) {
        List<CompassMarker> markers = new ArrayList<>();

        for (PingData ping : PingManager.INSTANCE.getPingsForDimension(player.dimension)) {
            // Calculate bearing from player to ping
            double dx = ping.getX() - player.posX;
            double dz = ping.getZ() - player.posZ;

            // atan2(-dx, dz) gives angle matching Minecraft's yaw convention
            // where 0 = South, 90 = West, -90 = East, 180 = North
            // We negate dx because MC's X axis is inverted relative to standard math
            float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
            // Normalize to 0-360
            bearing = ((bearing % 360) + 360) % 360;

            markers.add(new CompassMarker(bearing, PING_COLOR, ping.getAlpha()));
        }

        return markers;
    }

}
