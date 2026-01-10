package net.mbullington.michaelcraft.submods.adventure.compass;

import net.minecraft.util.ResourceLocation;

import javax.annotation.Nullable;

/**
 * Data class representing a marker on the compass HUD.
 */
public class CompassMarker {

    private final float bearing;  // 0-360 degrees (N=0, E=90, S=180, W=270)
    private final int color;      // ARGB color (used as tint for textures)
    private final float alpha;    // 0.0-1.0 transparency
    @Nullable
    private final ResourceLocation texture;  // null = triangle, non-null = 8x8 texture icon

    /**
     * Create a marker with a colored triangle (backward-compatible constructor).
     */
    public CompassMarker(float bearing, int color, float alpha) {
        this(bearing, color, alpha, null);
    }

    /**
     * Create a marker with an optional texture icon.
     */
    public CompassMarker(float bearing, int color, float alpha, @Nullable ResourceLocation texture) {
        this.bearing = bearing;
        this.color = color;
        this.alpha = alpha;
        this.texture = texture;
    }

    public float getBearing() {
        return bearing;
    }

    public int getColor() {
        return color;
    }

    public float getAlpha() {
        return alpha;
    }

    @Nullable
    public ResourceLocation getTexture() {
        return texture;
    }

}
