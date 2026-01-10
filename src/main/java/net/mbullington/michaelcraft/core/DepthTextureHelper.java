package net.mbullington.michaelcraft.core;

import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

import java.lang.reflect.Field;

/**
 * Helper class called from the coremod-injected bytecode.
 * This allows us to add Java-level logging and error checking.
 */
public class DepthTextureHelper {

    private static Field depthTextureField = null;

    /**
     * Called at the end of Framebuffer.createFramebuffer() by the coremod.
     * Creates a depth texture and attaches it to the framebuffer.
     */
    public static void setupDepthTexture(Framebuffer framebuffer) {
        if (!framebuffer.useDepth) {
            return;
        }

        int width = framebuffer.framebufferWidth;
        int height = framebuffer.framebufferHeight;

        // Save current FBO binding
        int previousFBO = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);

        // Generate depth texture
        int depthTexture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexture);

        // Allocate texture storage
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24,
                width, height, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (java.nio.FloatBuffer)null);

        // Set texture parameters
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

        // Bind the framebuffer we're modifying
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, framebuffer.framebufferObject);

        // Detach existing depth renderbuffer
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_RENDERBUFFER, 0);

        // Delete the renderbuffer (so depth writes don't go to it)
        if (framebuffer.depthBuffer > 0) {
            GL30.glDeleteRenderbuffers(framebuffer.depthBuffer);
        }

        // Attach our depth texture
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, depthTexture, 0);

        // Restore previous FBO
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFBO);

        // Store in the field added by the coremod
        setDepthTextureField(framebuffer, depthTexture);

        // Clear MC's depthBuffer field since we deleted the renderbuffer
        framebuffer.depthBuffer = 0;
    }

    private static void setDepthTextureField(Framebuffer framebuffer, int textureId) {
        if (depthTextureField == null) {
            try {
                depthTextureField = Framebuffer.class.getField("michaelcraft$depthTexture");
            } catch (NoSuchFieldException e) {
                System.err.println("[Michaelcraft] Failed to find michaelcraft$depthTexture field - coremod may not have added it");
                return;
            }
        }

        try {
            depthTextureField.setInt(framebuffer, textureId);
        } catch (IllegalAccessException e) {
            System.err.println("[Michaelcraft] Failed to set depth texture field: " + e.getMessage());
        }
    }
}
