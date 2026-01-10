package net.mbullington.michaelcraft.submods.adventure.compass;

import net.minecraft.entity.player.EntityPlayer;

import java.util.List;

/**
 * Interface for providing markers to the compass HUD.
 * Implement this to add custom markers from other systems (e.g., pings, waypoints).
 */
public interface ICompassMarkerProvider {

    /**
     * Get all markers to display on the compass for the current player.
     * Called every frame during compass rendering.
     *
     * @param player The player viewing the compass
     * @return List of markers to display (can be empty, must not be null)
     */
    List<CompassMarker> getCompassMarkers(EntityPlayer player);

}
