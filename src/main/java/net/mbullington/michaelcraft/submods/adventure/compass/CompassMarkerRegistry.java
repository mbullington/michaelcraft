package net.mbullington.michaelcraft.submods.adventure.compass;

import net.minecraft.entity.player.EntityPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Global registry for compass marker providers.
 * Other submods can register providers to add markers to the compass HUD.
 */
public final class CompassMarkerRegistry {

    private static final List<ICompassMarkerProvider> PROVIDERS = new CopyOnWriteArrayList<>();

    private CompassMarkerRegistry() {}

    /**
     * Register a marker provider.
     * @param provider The provider to register
     */
    public static void register(ICompassMarkerProvider provider) {
        PROVIDERS.add(provider);
    }

    /**
     * Unregister a marker provider.
     * @param provider The provider to unregister
     */
    public static void unregister(ICompassMarkerProvider provider) {
        PROVIDERS.remove(provider);
    }

    /**
     * Get all markers from all registered providers.
     * @param player The player viewing the compass
     * @return Combined list of all markers
     */
    public static List<CompassMarker> getAllMarkers(EntityPlayer player) {
        List<CompassMarker> allMarkers = new ArrayList<>();
        for (ICompassMarkerProvider provider : PROVIDERS) {
            List<CompassMarker> markers = provider.getCompassMarkers(player);
            if (markers != null) {
                allMarkers.addAll(markers);
            }
        }
        return allMarkers;
    }

}
