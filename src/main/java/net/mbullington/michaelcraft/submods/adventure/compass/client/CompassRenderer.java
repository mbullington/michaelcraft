package net.mbullington.michaelcraft.submods.adventure.compass.client;

import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarker;
import net.mbullington.michaelcraft.submods.adventure.compass.CompassMarkerRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

import java.util.List;

/**
 * Renders the compass HUD overlay at the top of the screen.
 */
@SideOnly(Side.CLIENT)
public class CompassRenderer extends Gui {

    // Compass display settings
    private static final int COMPASS_WIDTH = 200;
    private static final int COMPASS_HEIGHT = 14;
    private static final int COMPASS_Y = 6;
    private static final float FOV_DEGREES = 90f;  // How many degrees the compass shows

    // Colors (more subtle)
    private static final int COLOR_BACKGROUND = 0x60000000;  // More transparent black
    private static final int COLOR_CARDINAL = 0xDDFFFFFF;    // Slightly transparent white for N, S, E, W
    private static final int COLOR_INTERCARDINAL = 0xAA888888;  // Subtle gray for NE, SE, SW, NW
    private static final int COLOR_TICK = 0x66666666;        // Very subtle tick marks
    private static final int COLOR_CENTER = 0xCCFF6600;      // Slightly transparent orange center marker

    // Cardinal directions with their bearings
    private static final String[] CARDINALS = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    private static final float[] CARDINAL_BEARINGS = {0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f};

    @SubscribeEvent
    public void onRenderGameOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;

        if (player == null) return;

        // Check if player is holding a compass
        boolean hasCompass = player.getHeldItemMainhand().getItem() == Items.COMPASS ||
                             player.getHeldItemOffhand().getItem() == Items.COMPASS;
        if (!hasCompass) return;

        renderCompass(mc, player, event.getPartialTicks(), event.getResolution());
    }

    private void renderCompass(Minecraft mc, EntityPlayer player, float partialTicks, ScaledResolution resolution) {
        int screenWidth = resolution.getScaledWidth();
        int centerX = screenWidth / 2;
        int compassLeft = centerX - COMPASS_WIDTH / 2;
        int compassRight = centerX + COMPASS_WIDTH / 2;

        // Calculate player's current bearing (0-360, where 0 = South in MC, but we want 0 = North)
        float yaw = player.prevRotationYaw + (player.rotationYaw - player.prevRotationYaw) * partialTicks;
        float playerBearing = ((yaw % 360) + 360) % 360;

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableDepth();

        // Draw background
        drawRect(compassLeft, COMPASS_Y, compassRight, COMPASS_Y + COMPASS_HEIGHT, COLOR_BACKGROUND);

        // Draw cardinal directions and tick marks
        for (int i = 0; i < CARDINALS.length; i++) {
            float bearing = CARDINAL_BEARINGS[i];
            int x = bearingToScreenX(bearing, playerBearing, centerX);

            if (x >= compassLeft && x <= compassRight) {
                String label = CARDINALS[i];
                int color = (label.length() == 1) ? COLOR_CARDINAL : COLOR_INTERCARDINAL;
                int textWidth = mc.fontRenderer.getStringWidth(label);
                mc.fontRenderer.drawStringWithShadow(label, x - textWidth / 2f, COMPASS_Y + 2, color);
            }
        }

        // Draw tick marks every 15 degrees
        for (int deg = 0; deg < 360; deg += 15) {
            // Skip cardinal positions (already have labels)
            boolean isCardinal = false;
            for (float cb : CARDINAL_BEARINGS) {
                if (Math.abs(deg - cb) < 1) {
                    isCardinal = true;
                    break;
                }
            }

            if (!isCardinal) {
                int x = bearingToScreenX(deg, playerBearing, centerX);
                if (x >= compassLeft && x <= compassRight) {
                    drawRect(x, COMPASS_Y + COMPASS_HEIGHT - 4, x + 1, COMPASS_Y + COMPASS_HEIGHT - 2, COLOR_TICK);
                }
            }
        }

        // Draw center marker (player's look direction) - small triangle/line
        drawRect(centerX, COMPASS_Y + COMPASS_HEIGHT - 2, centerX + 1, COMPASS_Y + COMPASS_HEIGHT, COLOR_CENTER);

        // Draw markers from providers
        List<CompassMarker> markers = CompassMarkerRegistry.getAllMarkers(player);
        for (CompassMarker marker : markers) {
            int x = bearingToScreenX(marker.getBearing(), playerBearing, centerX);
            if (x >= compassLeft + 5 && x <= compassRight - 5) {
                renderMarker(x, marker);
            }
        }

        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    }

    /**
     * Convert a world bearing to screen X coordinate.
     */
    private int bearingToScreenX(float bearing, float playerBearing, int centerX) {
        float offset = bearing - playerBearing;

        // Normalize to -180 to 180
        while (offset > 180) offset -= 360;
        while (offset < -180) offset += 360;

        // Map to screen X
        float pixelsPerDegree = COMPASS_WIDTH / FOV_DEGREES;
        return centerX + (int)(offset * pixelsPerDegree);
    }

    /**
     * Render a marker on the compass.
     */
    private void renderMarker(int x, CompassMarker marker) {
        ResourceLocation texture = marker.getTexture();

        if (texture != null) {
            renderTexturedMarker(x, marker, texture);
        } else {
            renderTriangleMarker(x, marker);
        }
    }

    /**
     * Render a textured marker (8x8 icon).
     */
    private void renderTexturedMarker(int x, CompassMarker marker, ResourceLocation texture) {
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(texture);

        int color = marker.getColor();
        float alpha = marker.getAlpha();

        // Extract color components for tinting
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;

        GlStateManager.color(r, g, b, alpha);
        GlStateManager.enableTexture2D();

        // Draw 8x8 texture centered at x, positioned at top of compass
        int y = COMPASS_Y + 3;
        int size = 8;

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buffer.pos(x - size / 2, y + size, 0).tex(0, 1).endVertex();
        buffer.pos(x + size / 2, y + size, 0).tex(1, 1).endVertex();
        buffer.pos(x + size / 2, y, 0).tex(1, 0).endVertex();
        buffer.pos(x - size / 2, y, 0).tex(0, 0).endVertex();
        tessellator.draw();

        GlStateManager.color(1f, 1f, 1f, 1f);  // Reset color
    }

    /**
     * Render a triangle marker (original style).
     */
    private void renderTriangleMarker(int x, CompassMarker marker) {
        int color = marker.getColor();
        float alpha = marker.getAlpha();

        // Apply alpha to color
        int a = (int)(((color >> 24) & 0xFF) * alpha);
        int rgb = color & 0x00FFFFFF;
        int finalColor = (a << 24) | rgb;

        // White border color with same alpha
        int borderColor = (a << 24) | 0xFFFFFF;

        // Draw a diamond/triangle pointing down (more visible shape)
        int y = COMPASS_Y + 4;

        // White border - downward pointing triangle
        drawRect(x - 2, y, x + 3, y + 1, borderColor);      // top row wide
        drawRect(x - 1, y + 1, x + 2, y + 2, borderColor);  // middle row
        drawRect(x, y + 2, x + 1, y + 3, borderColor);      // bottom point

        // Red inner triangle
        drawRect(x - 1, y, x + 2, y + 1, finalColor);       // top row
        drawRect(x, y + 1, x + 1, y + 2, finalColor);       // bottom point
    }

}
