package net.mbullington.michaelcraft.submods.ping.client;

import net.mbullington.michaelcraft.submods.ping.PingData;
import net.mbullington.michaelcraft.submods.ping.PingManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;

/**
 * Renders 3D ping markers in the world, visible through walls.
 */
@SideOnly(Side.CLIENT)
public class PingRenderer {

    private static final float BASE_MARKER_SIZE = 0.5f;
    private static final float BASE_BEAM_WIDTH = 0.1f;
    private static final float BASE_BEAM_HEIGHT = 3.0f;
    private static final float BASE_TEXT_SCALE = 0.025f;

    // Distance at which scaling is 1.0 (baseline)
    private static final float REFERENCE_DISTANCE = 10.0f;
    // Minimum scale (when very close)
    private static final float MIN_SCALE = 0.3f;
    // Maximum scale (when very far) - use sqrt for gentler scaling at distance
    private static final float MAX_SCALE = 4.0f;
    // Maximum visibility distance in blocks
    private static final float MAX_VISIBILITY_DISTANCE = 300.0f;

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;

        if (player == null) return;

        for (PingData ping : PingManager.INSTANCE.getPingsForDimension(player.dimension)) {
            renderPing(ping, event.getPartialTicks());
        }
    }

    private void renderPing(PingData ping, float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;

        // Calculate render position relative to camera
        double playerX = player.lastTickPosX + (player.posX - player.lastTickPosX) * partialTicks;
        double playerY = player.lastTickPosY + (player.posY - player.lastTickPosY) * partialTicks;
        double playerZ = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partialTicks;

        double renderX = ping.getX() - playerX;
        double renderY = ping.getY() - playerY;
        double renderZ = ping.getZ() - playerZ;

        // Calculate distance for scaling - use sqrt for gentler scaling at distance
        float distance = (float) Math.sqrt(renderX * renderX + renderY * renderY + renderZ * renderZ);

        // Don't render if beyond max visibility distance
        if (distance > MAX_VISIBILITY_DISTANCE) {
            return;
        }

        float rawScale = (float) Math.sqrt(distance / REFERENCE_DISTANCE);
        float distanceScale = Math.max(MIN_SCALE, Math.min(MAX_SCALE, rawScale));

        float alpha = ping.getAlpha();

        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();

        // Enable rendering through walls
        GlStateManager.disableDepth();
        GlStateManager.disableCull();
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();

        GlStateManager.translate(renderX, renderY, renderZ);

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();

        // Render vertical beam (scaled with distance)
        renderBeam(buffer, tessellator, alpha, distanceScale);

        // Render 3D diamond marker (scaled with distance)
        renderMarker(buffer, tessellator, alpha, distanceScale);

        // Render distance text (distance-independent size)
        renderDistanceText(ping, player, alpha, distance);

        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();

        GlStateManager.popAttrib();
        GlStateManager.popMatrix();
    }

    private void renderBeam(BufferBuilder buffer, Tessellator tessellator, float alpha, float scale) {
        float r = 1.0f, g = 0.8f, b = 0.2f; // Yellow-orange color
        float w = BASE_BEAM_WIDTH * scale;
        float h = BASE_BEAM_HEIGHT * scale;

        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);

        // Front face
        buffer.pos(-w, 0, w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(w, 0, w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(w, h, w).color(r, g, b, alpha * 0.1f).endVertex();
        buffer.pos(-w, h, w).color(r, g, b, alpha * 0.1f).endVertex();

        // Back face
        buffer.pos(w, 0, -w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(-w, 0, -w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(-w, h, -w).color(r, g, b, alpha * 0.1f).endVertex();
        buffer.pos(w, h, -w).color(r, g, b, alpha * 0.1f).endVertex();

        // Left face
        buffer.pos(-w, 0, -w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(-w, 0, w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(-w, h, w).color(r, g, b, alpha * 0.1f).endVertex();
        buffer.pos(-w, h, -w).color(r, g, b, alpha * 0.1f).endVertex();

        // Right face
        buffer.pos(w, 0, w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(w, 0, -w).color(r, g, b, alpha * 0.6f).endVertex();
        buffer.pos(w, h, -w).color(r, g, b, alpha * 0.1f).endVertex();
        buffer.pos(w, h, w).color(r, g, b, alpha * 0.1f).endVertex();

        tessellator.draw();
    }

    private void renderMarker(BufferBuilder buffer, Tessellator tessellator, float alpha, float scale) {
        float r = 1.0f, g = 0.3f, b = 0.3f; // Red color
        float s = BASE_MARKER_SIZE * scale;
        float w = s * 0.7f; // Width of the octahedron

        buffer.begin(GL11.GL_TRIANGLES, DefaultVertexFormats.POSITION_COLOR);

        // 3D Octahedron - 8 triangular faces
        // Top 4 faces (connecting top vertex to middle square)
        // Top-Front-Right
        buffer.pos(0, s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, w).color(r, g, b, alpha).endVertex();
        buffer.pos(w, 0, 0).color(r, g, b, alpha).endVertex();

        // Top-Right-Back
        buffer.pos(0, s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(w, 0, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, -w).color(r, g, b, alpha).endVertex();

        // Top-Back-Left
        buffer.pos(0, s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, -w).color(r, g, b, alpha).endVertex();
        buffer.pos(-w, 0, 0).color(r, g, b, alpha).endVertex();

        // Top-Left-Front
        buffer.pos(0, s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(-w, 0, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, w).color(r, g, b, alpha).endVertex();

        // Bottom 4 faces (connecting bottom vertex to middle square)
        // Bottom-Front-Left
        buffer.pos(0, -s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(-w, 0, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, w).color(r, g, b, alpha).endVertex();

        // Bottom-Left-Back
        buffer.pos(0, -s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, -w).color(r, g, b, alpha).endVertex();
        buffer.pos(-w, 0, 0).color(r, g, b, alpha).endVertex();

        // Bottom-Back-Right
        buffer.pos(0, -s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(w, 0, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, -w).color(r, g, b, alpha).endVertex();

        // Bottom-Right-Front
        buffer.pos(0, -s, 0).color(r, g, b, alpha).endVertex();
        buffer.pos(0, 0, w).color(r, g, b, alpha).endVertex();
        buffer.pos(w, 0, 0).color(r, g, b, alpha).endVertex();

        tessellator.draw();
    }

    private void renderDistanceText(PingData ping, EntityPlayer player, float alpha, float distance) {
        int distanceInt = (int) distance;

        String text = distanceInt + "m";
        if (!ping.getPlayerName().equals(player.getName())) {
            text = ping.getPlayerName() + " - " + text;
        }

        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.pushMatrix();

        // Position above marker (fixed offset)
        GlStateManager.translate(0, BASE_MARKER_SIZE + 0.5f, 0);

        // Billboard to face camera
        GlStateManager.rotate(-mc.getRenderManager().playerViewY, 0, 1, 0);
        GlStateManager.rotate(mc.getRenderManager().playerViewX, 1, 0, 0);

        // Scale text proportionally to distance so it appears the same size on screen
        float textScale = BASE_TEXT_SCALE * (distance / REFERENCE_DISTANCE);
        GlStateManager.scale(-textScale, -textScale, textScale);

        GlStateManager.enableTexture2D();

        int textWidth = mc.fontRenderer.getStringWidth(text);
        int color = ((int) (alpha * 255) << 24) | 0xFFFFFF;
        mc.fontRenderer.drawString(text, -textWidth / 2, 0, color);

        GlStateManager.disableTexture2D();
        GlStateManager.popMatrix();
    }

}
