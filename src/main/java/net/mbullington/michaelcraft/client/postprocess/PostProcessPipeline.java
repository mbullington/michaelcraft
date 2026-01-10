package net.mbullington.michaelcraft.client.postprocess;

import net.mbullington.michaelcraft.Michaelcraft;
import net.mbullington.michaelcraft.Reference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;

/**
 * Main post-processing pipeline manager.
 * Handles rendering post-processing effects after the world is rendered.
 */
@SideOnly(Side.CLIENT)
public class PostProcessPipeline {

    private static PostProcessPipeline instance;

    // Shader programs
    private ShaderProgram compositeShader;
    private ShaderProgram bloomDownsampleShader;
    private ShaderProgram bloomUpsampleShader;
    private ShaderProgram cmaaEdgeShader;
    private ShaderProgram cmaaBlendShader;
    private ShaderProgram sunShaftOcclusionShader;
    private ShaderProgram sunShaftBlurShader;

    // Work framebuffers for ping-pong rendering
    private Framebuffer workBuffer;
    private Framebuffer workBuffer2;  // Second buffer for AA passes

    // CMAA edge texture and FBO
    private int cmaaEdgeTexture = -1;
    private int cmaaEdgeFBO = -1;
    private boolean cmaaInitialized = false;

    // Sun shaft framebuffers (occlusion + radial blur approach)
    private Framebuffer sunShaftOcclusionBuffer;  // Half-res occlusion mask
    private Framebuffer sunShaftBuffer;           // Half-res blurred output
    private boolean enableSunShafts = true;

    // Bloom mip chain (COD:AW style pyramid)
    private static final int BLOOM_MIP_COUNT = 6;
    private int[] bloomMipTextures = new int[BLOOM_MIP_COUNT];
    private int[] bloomMipFBOs = new int[BLOOM_MIP_COUNT];
    private int[] bloomMipWidths = new int[BLOOM_MIP_COUNT];
    private int[] bloomMipHeights = new int[BLOOM_MIP_COUNT];
    private boolean bloomInitialized = false;

    // Depth texture field (read from MixinFramebuffer via reflection)
    // The Mixin adds a field named "michaelcraft$depthTexture" to Framebuffer
    private Field depthTextureField = null;
    private boolean depthFieldInitialized = false;

    // Cached depth texture from the main framebuffer
    private int cachedDepthTexture = -1;

    // Our own depth texture copy (to preserve depth before MC clears it)
    private int depthTextureCopy = -1;
    private int depthCopyWidth = -1;
    private int depthCopyHeight = -1;
    // FBO for depth copy (needed for glBlitFramebuffer)
    private int depthCopyFBO = -1;

    // State
    private boolean initialized = false;
    private boolean enabled = true;
    private int lastWidth = -1;
    private int lastHeight = -1;


    // Feature toggles (intensity/threshold values are now in shaders as #defines)
    private boolean enableBloom = true;
    private boolean enableTonemapping = true;
    private boolean enableEdgeHighlight = true;
    private boolean enableSSAO = true;
    private boolean enableCMAA = true;
    private boolean enableContactShadows = true;

    // Debug view mode: 0 = off, 1 = depth, 2 = normals, 3 = SSAO only
    private int debugView = 0;
    public static final int DEBUG_OFF = 0;
    public static final int DEBUG_DEPTH = 1;
    public static final int DEBUG_NORMALS = 2;
    public static final int DEBUG_SSAO = 3;

    // Dev shader path - when set, loads shaders from filesystem instead of JAR
    private String devShaderPath = null;

    // Cached sun position in view space (captured from RenderGlobal via mixin)
    private float[] cachedSunViewPosition = new float[4];
    private float[] cachedProjectionMatrix = new float[16];
    private boolean sunPositionValid = false;

    // Auto-exposure state
    private boolean enableAutoExposure = true;
    private float currentExposure = 1.8f;  // Start at default exposure
    private float adaptationSpeed = 2.0f;  // ~0.5s adaptation (slower)
    private float minExposure = 0.9f;
    private float maxExposure = 2.5f;
    private float targetMiddleGray = 0.20f;
    private long lastFrameTime = 0;

    // Camera settings for depth linearization
    // Near plane is hardcoded in MC (0.05)
    // Far plane = renderDistance * 16 * sqrt(2) ≈ renderDistance * 22.627
    private static final float NEAR_PLANE = 0.05f;
    private static final float SQRT_2 = 1.4142135623730951f;

    private PostProcessPipeline() {}

    public static PostProcessPipeline getInstance() {
        if (instance == null) {
            instance = new PostProcessPipeline();
        }
        return instance;
    }

    /**
     * Initialize the post-processing pipeline.
     * Call this after OpenGL context is ready.
     */
    public void init() {
        if (initialized) return;

        Michaelcraft.LOGGER.info("Initializing post-processing pipeline...");

        // Load shaders
        compositeShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/composite.fsh")
        );

        if (!compositeShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile composite shader!");
            enabled = false;
            return;
        }

        // Load bloom shaders
        bloomDownsampleShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/bloom_downsample.fsh")
        );

        if (!bloomDownsampleShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile bloom downsample shader!");
            enableBloom = false;
        }

        bloomUpsampleShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/bloom_upsample.fsh")
        );

        if (!bloomUpsampleShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile bloom upsample shader!");
            enableBloom = false;
        }

        // Load CMAA shaders
        cmaaEdgeShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/cmaa_edge.fsh")
        );

        if (!cmaaEdgeShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile CMAA edge shader!");
            enableCMAA = false;
        }

        cmaaBlendShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/cmaa_blend.fsh")
        );

        if (!cmaaBlendShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile CMAA blend shader!");
            enableCMAA = false;
        }

        // Load sun shaft shaders (occlusion + radial blur approach)
        sunShaftOcclusionShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/sunshaft_occlusion.fsh")
        );

        if (!sunShaftOcclusionShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile sun shaft occlusion shader!");
            enableSunShafts = false;
        }

        sunShaftBlurShader = new ShaderProgram(
            new ResourceLocation(Reference.MOD_ID, "shaders/post/fullscreen.vsh"),
            new ResourceLocation(Reference.MOD_ID, "shaders/post/sunshaft_blur.fsh")
        );

        if (!sunShaftBlurShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to compile sun shaft blur shader!");
            enableSunShafts = false;
        }

        initialized = true;
        Michaelcraft.LOGGER.info("Post-processing pipeline initialized.");
    }

    /**
     * Called when the main framebuffer is resized.
     */
    public void resize(int width, int height) {
        if (width == lastWidth && height == lastHeight) return;

        lastWidth = width;
        lastHeight = height;

        // Recreate work buffers
        if (workBuffer != null) {
            workBuffer.deleteFramebuffer();
        }
        workBuffer = new Framebuffer(width, height, false);
        workBuffer.setFramebufferFilter(GL11.GL_LINEAR);

        if (workBuffer2 != null) {
            workBuffer2.deleteFramebuffer();
        }
        workBuffer2 = new Framebuffer(width, height, false);
        workBuffer2.setFramebufferFilter(GL11.GL_LINEAR);

        // Recreate sun shaft buffers (half-res for performance)
        if (sunShaftOcclusionBuffer != null) {
            sunShaftOcclusionBuffer.deleteFramebuffer();
        }
        sunShaftOcclusionBuffer = new Framebuffer(width / 2, height / 2, false);
        sunShaftOcclusionBuffer.setFramebufferFilter(GL11.GL_LINEAR);

        if (sunShaftBuffer != null) {
            sunShaftBuffer.deleteFramebuffer();
        }
        sunShaftBuffer = new Framebuffer(width / 2, height / 2, false);
        sunShaftBuffer.setFramebufferFilter(GL11.GL_LINEAR);

        // Recreate CMAA edge texture
        recreateCMAAEdgeTexture(width, height);

        // Recreate bloom mip chain
        recreateBloomMipChain(width, height);

        Michaelcraft.LOGGER.debug("Post-process buffers resized to {}x{}", width, height);
    }

    /**
     * Create or recreate the bloom mip chain textures and FBOs.
     * Each level is half the size of the previous.
     */
    private void recreateBloomMipChain(int baseWidth, int baseHeight) {
        // Clean up old resources
        cleanupBloomMipChain();

        int mipWidth = baseWidth / 2;
        int mipHeight = baseHeight / 2;

        for (int i = 0; i < BLOOM_MIP_COUNT; i++) {
            // Ensure minimum size
            mipWidth = Math.max(1, mipWidth);
            mipHeight = Math.max(1, mipHeight);

            bloomMipWidths[i] = mipWidth;
            bloomMipHeights[i] = mipHeight;

            // Create texture (RGBA16F for quality, prevents banding)
            bloomMipTextures[i] = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, bloomMipTextures[i]);
            // Use RGBA16F for HDR-quality bloom
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F,
                    mipWidth, mipHeight, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (java.nio.FloatBuffer)null);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

            // Create FBO
            bloomMipFBOs[i] = GL30.glGenFramebuffers();
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bloomMipFBOs[i]);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                    GL11.GL_TEXTURE_2D, bloomMipTextures[i], 0);

            // Check completeness
            int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
            if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
                Michaelcraft.LOGGER.error("Bloom mip {} FBO incomplete: {}", i, status);
            }

            // Next mip is half size
            mipWidth /= 2;
            mipHeight /= 2;
        }

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);

        bloomInitialized = true;
    }

    /**
     * Clean up bloom mip chain resources.
     */
    private void cleanupBloomMipChain() {
        for (int i = 0; i < BLOOM_MIP_COUNT; i++) {
            if (bloomMipTextures[i] > 0) {
                GL11.glDeleteTextures(bloomMipTextures[i]);
                bloomMipTextures[i] = 0;
            }
            if (bloomMipFBOs[i] > 0) {
                GL30.glDeleteFramebuffers(bloomMipFBOs[i]);
                bloomMipFBOs[i] = 0;
            }
        }
        bloomInitialized = false;
    }

    /**
     * Create or recreate the CMAA edge texture and FBO.
     * The edge texture stores edge flags (R) and luma (G) for each pixel.
     */
    private void recreateCMAAEdgeTexture(int width, int height) {
        // Clean up old resources
        cleanupCMAAEdgeTexture();

        // Create edge texture (RG8 would be ideal but RGBA8 is more compatible)
        cmaaEdgeTexture = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, cmaaEdgeTexture);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8,
                width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer)null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);

        // Create FBO
        cmaaEdgeFBO = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, cmaaEdgeFBO);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, cmaaEdgeTexture, 0);

        // Check completeness
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            Michaelcraft.LOGGER.error("CMAA edge FBO incomplete: {}", status);
        }

        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);

        cmaaInitialized = true;
    }

    /**
     * Clean up CMAA edge texture resources.
     */
    private void cleanupCMAAEdgeTexture() {
        if (cmaaEdgeTexture > 0) {
            GL11.glDeleteTextures(cmaaEdgeTexture);
            cmaaEdgeTexture = -1;
        }
        if (cmaaEdgeFBO > 0) {
            GL30.glDeleteFramebuffers(cmaaEdgeFBO);
            cmaaEdgeFBO = -1;
        }
        cmaaInitialized = false;
    }

    /**
     * Capture the world depth texture.
     * Called from MixinEntityRenderer BEFORE the depth clear that happens before hand rendering.
     *
     * IMPORTANT: We must COPY the depth texture here because MC will clear it right after this call.
     * The clear happens before renderHand, so if we just cache the texture ID, by the time
     * render() is called (at RETURN of renderWorldPass), the depth will already be cleared to 1.0.
     */
    public void captureWorldDepth() {
        if (!initialized || !enabled) return;

        // Note: Sun position was already captured by MixinRenderGlobal during renderSky(),
        // which happens BEFORE this captureWorldDepth() is called.
        // sunPositionValid will be true if the sun was rendered this frame.
        // We DON'T invalidate here because renderSky already ran. The invalidation
        // happens in captureCelestialMatrix() if the sun was visible.

        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer mainBuffer = mc.getFramebuffer();
        if (mainBuffer == null) return;

        int width = mainBuffer.framebufferWidth;
        int height = mainBuffer.framebufferHeight;

        // Get the depth texture from the coremod-modified framebuffer
        cachedDepthTexture = getDepthTexture(mainBuffer);
        if (cachedDepthTexture <= 0) {
            return;
        }

        // Ensure our depth copy texture exists and is the right size
        ensureDepthCopyTexture(width, height);

        // Save GL state
        int previousFBO = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);

        // Blit depth from mainBuffer to our depth copy FBO
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, mainBuffer.framebufferObject);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, depthCopyFBO);
        GL30.glBlitFramebuffer(
            0, 0, width, height,
            0, 0, width, height,
            GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST
        );

        // Restore FBO
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, previousFBO);

    }

    /**
     * Capture the celestial modelview matrix to calculate sun position.
     * Called from MixinRenderGlobal at the moment when the GL modelview matrix
     * contains both camera transform and celestial rotations.
     *
     * This is how ShadersMod/OptiFine/Iris calculate the sunPosition uniform.
     */
    public void captureCelestialMatrix() {
        FloatBuffer modelView = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelView);
        float[] mv = new float[16];
        modelView.get(mv);

        // Also capture the projection matrix at this moment (perspective projection)
        // We need this because during post-processing, the projection is orthographic
        FloatBuffer projection = BufferUtils.createFloatBuffer(16);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
        projection.get(cachedProjectionMatrix);

        // Transform sun position (0, 100, 0, 0) by modelview matrix
        // The sun is at (0, 100, 0) in Minecraft's celestial coordinate system.
        // Matrix is column-major: M[col*4 + row]
        // result = M * (0, 100, 0, 0) = column1 * 100
        cachedSunViewPosition[0] = mv[4] * 100.0f;  // mv[0*4+0]*0 + mv[1*4+0]*100 + mv[2*4+0]*0 + mv[3*4+0]*0
        cachedSunViewPosition[1] = mv[5] * 100.0f;  // mv[0*4+1]*0 + mv[1*4+1]*100 + mv[2*4+1]*0 + mv[3*4+1]*0
        cachedSunViewPosition[2] = mv[6] * 100.0f;  // mv[0*4+2]*0 + mv[1*4+2]*100 + mv[2*4+2]*0 + mv[3*4+2]*0
        cachedSunViewPosition[3] = mv[7] * 100.0f;  // mv[0*4+3]*0 + mv[1*4+3]*100 + mv[2*4+3]*0 + mv[3*4+3]*0

        sunPositionValid = true;
    }

    /**
     * Ensure our depth copy texture and FBO exist and are the right size.
     */
    private void ensureDepthCopyTexture(int width, int height) {
        if (depthTextureCopy > 0 && depthCopyWidth == width && depthCopyHeight == height) {
            return; // Already correct size
        }

        // Clean up old resources
        if (depthTextureCopy > 0) {
            GL11.glDeleteTextures(depthTextureCopy);
        }
        if (depthCopyFBO > 0) {
            GL30.glDeleteFramebuffers(depthCopyFBO);
        }

        // Create depth texture
        depthTextureCopy = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTextureCopy);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL14.GL_DEPTH_COMPONENT24,
                width, height, 0, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (java.nio.FloatBuffer)null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);

        // Create FBO with depth attachment
        depthCopyFBO = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, depthCopyFBO);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT,
                GL11.GL_TEXTURE_2D, depthTextureCopy, 0);

        // Disable color buffer (depth-only FBO)
        GL11.glDrawBuffer(GL11.GL_NONE);
        GL11.glReadBuffer(GL11.GL_NONE);

        // Check completeness
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            Michaelcraft.LOGGER.error("Depth copy FBO incomplete: {}", status);
        }

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);

        depthCopyWidth = width;
        depthCopyHeight = height;
    }

    /**
     * Render post-processing effects.
     * Called from MixinEntityRenderer after world render.
     */
    public void render(float partialTicks) {
        if (!initialized || !enabled) return;

        Minecraft mc = Minecraft.getMinecraft();
        Framebuffer mainBuffer = mc.getFramebuffer();

        if (mainBuffer == null) return;

        // Ensure buffers are the right size
        resize(mainBuffer.framebufferWidth, mainBuffer.framebufferHeight);

        // Save GL state
        GlStateManager.pushMatrix();
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        GlStateManager.ortho(0, 1, 0, 1, -1, 1);
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.loadIdentity();

        GlStateManager.disableDepth();
        GlStateManager.disableBlend();
        GlStateManager.disableLighting();
        GlStateManager.disableFog();

        // Copy main buffer color to work buffer (so we can read from it)
        copyFramebuffer(mainBuffer, workBuffer);

        // Run bloom passes if enabled
        if (enableBloom && bloomInitialized) {
            renderBloomPasses(workBuffer);
        }

        // Update auto-exposure (samples scene luminance from work buffer)
        if (enableAutoExposure) {
            updateAutoExposure(workBuffer);
        }

        // Render sun shaft pass (if sun is visible)
        boolean hasSunShafts = false;
        if (enableSunShafts && sunShaftBuffer != null) {
            hasSunShafts = renderSunShaftPass(partialTicks);
        }

        // Render composite pass TO workBuffer, reading color FROM workBuffer copy
        // and depth FROM mainBuffer's depth texture
        // We render to workBuffer to avoid reading from our render target's depth
        renderCompositePass(workBuffer, workBuffer, partialTicks, hasSunShafts);

        // Run CMAA anti-aliasing passes if enabled (after all other effects)
        if (enableCMAA && cmaaInitialized) {
            renderCMAAPasses(workBuffer);
        }

        // Copy result back to main buffer
        copyFramebuffer(workBuffer, mainBuffer);

        // Restore GL state
        GlStateManager.enableDepth();
        GlStateManager.enableBlend();
        // Restore default blend function (bloom uses GL_ONE, GL_ONE for additive)
        GlStateManager.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GlStateManager.matrixMode(GL11.GL_PROJECTION);
        GlStateManager.popMatrix();
        GlStateManager.matrixMode(GL11.GL_MODELVIEW);
        GlStateManager.popMatrix();

        // Rebind main framebuffer
        mainBuffer.bindFramebuffer(false);

        // Invalidate sun position for next frame
        // (will be set again by MixinRenderGlobal if sun is rendered)
        sunPositionValid = false;
    }

    /**
     * Run the COD:AW style bloom pyramid.
     * 1. Downsample with threshold extraction
     * 2. Progressive downsampling to build mip chain
     * 3. Progressive upsampling with additive blending
     */
    private void renderBloomPasses(Framebuffer source) {
        // Phase 1: Downsample pyramid
        // First pass: threshold extract + downsample from source to mip0
        renderBloomDownsample(source.framebufferTexture, 0, true,
                source.framebufferWidth, source.framebufferHeight);

        // Subsequent passes: downsample mip[i-1] to mip[i]
        for (int i = 1; i < BLOOM_MIP_COUNT; i++) {
            renderBloomDownsample(bloomMipTextures[i - 1], i, false,
                    bloomMipWidths[i - 1], bloomMipHeights[i - 1]);
        }

        // Phase 2: Upsample pyramid (additive blending)
        // Start from smallest mip and work up
        for (int i = BLOOM_MIP_COUNT - 2; i >= 0; i--) {
            renderBloomUpsample(bloomMipTextures[i + 1], i,
                    bloomMipWidths[i + 1], bloomMipHeights[i + 1]);
        }
    }

    /**
     * Run CMAA (Morphological Anti-Aliasing) passes.
     * Pass 1: Edge detection - detect edges and store in edge texture
     * Pass 2: Blend - use edge info to blend pixels for smooth edges
     */
    private void renderCMAAPasses(Framebuffer source) {
        int width = source.framebufferWidth;
        int height = source.framebufferHeight;

        // Pass 1: Edge detection
        // Render to edge texture, reading from source color
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, cmaaEdgeFBO);
        GL11.glViewport(0, 0, width, height);

        cmaaEdgeShader.bind();

        // Bind source color texture
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(source.framebufferTexture);
        cmaaEdgeShader.setUniform1i("colorTex", 0);

        // Set uniforms (edgeThreshold is now a #define in shader)
        cmaaEdgeShader.setUniform2f("texelSize", 1.0f / width, 1.0f / height);

        drawFullscreenQuad();
        ShaderProgram.unbind();

        // Pass 2: Blend
        // Render to workBuffer2, reading from source color AND edge texture
        workBuffer2.bindFramebuffer(false);
        GL11.glViewport(0, 0, width, height);

        cmaaBlendShader.bind();

        // Bind source color texture
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(source.framebufferTexture);
        cmaaBlendShader.setUniform1i("colorTex", 0);

        // Bind edge texture
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
        GlStateManager.bindTexture(cmaaEdgeTexture);
        cmaaBlendShader.setUniform1i("edgeTex", 1);

        // Set uniforms (blendStrength is now a #define in shader)
        cmaaBlendShader.setUniform2f("texelSize", 1.0f / width, 1.0f / height);

        drawFullscreenQuad();
        ShaderProgram.unbind();

        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);

        // Copy result back to source buffer
        copyFramebuffer(workBuffer2, source);
    }

    /**
     * Downsample from source texture to a bloom mip level.
     */
    private void renderBloomDownsample(int sourceTexture, int destMip, boolean applyThreshold,
                                       int sourceWidth, int sourceHeight) {
        // Bind destination FBO
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bloomMipFBOs[destMip]);
        GL11.glViewport(0, 0, bloomMipWidths[destMip], bloomMipHeights[destMip]);

        bloomDownsampleShader.bind();

        // Bind source texture
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(sourceTexture);
        bloomDownsampleShader.setUniform1i("sourceTex", 0);

        // Set uniforms (threshold/knee are now #defines in shader)
        bloomDownsampleShader.setUniform2f("texelSize", 1.0f / sourceWidth, 1.0f / sourceHeight);
        bloomDownsampleShader.setUniform1i("mipLevel", applyThreshold ? 0 : 1);

        drawFullscreenQuad();

        ShaderProgram.unbind();
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
    }

    /**
     * Upsample from a smaller mip and blend into a larger mip.
     */
    private void renderBloomUpsample(int sourceTexture, int destMip,
                                     int sourceWidth, int sourceHeight) {
        // Bind destination FBO
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bloomMipFBOs[destMip]);
        GL11.glViewport(0, 0, bloomMipWidths[destMip], bloomMipHeights[destMip]);

        // Enable additive blending for accumulating bloom
        GlStateManager.enableBlend();
        GlStateManager.blendFunc(GL11.GL_ONE, GL11.GL_ONE);

        bloomUpsampleShader.bind();

        // Bind source texture (smaller mip)
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(sourceTexture);
        bloomUpsampleShader.setUniform1i("sourceTex", 0);

        // Bind destination texture (current mip, for reading during blend)
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
        GlStateManager.bindTexture(bloomMipTextures[destMip]);
        bloomUpsampleShader.setUniform1i("destTex", 1);

        // Set uniforms (filterRadius is now a #define in shader)
        bloomUpsampleShader.setUniform2f("texelSize", 1.0f / sourceWidth, 1.0f / sourceHeight);

        drawFullscreenQuad();

        ShaderProgram.unbind();
        GlStateManager.disableBlend();
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
    }

    private void renderCompositePass(Framebuffer target, Framebuffer source, float partialTicks, boolean hasSunShafts) {
        Minecraft mc = Minecraft.getMinecraft();

        // Restore viewport to target size
        GL11.glViewport(0, 0, target.framebufferWidth, target.framebufferHeight);
        target.bindFramebuffer(false);

        compositeShader.bind();

        // Bind source texture to texture unit 0
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(source.framebufferTexture);
        compositeShader.setUniform1i("colorTex", 0);

        // Calculate far plane from render distance (needed for depth and fog)
        // Far plane = renderDistance * 16 * sqrt(2)
        int renderDistance = mc.gameSettings.renderDistanceChunks;
        float farPlane = renderDistance * 16.0f * SQRT_2;

        // Bind depth texture to texture unit 1
        // Use our COPY of the depth texture (captured before MC cleared it)
        int depthTex = depthTextureCopy;

        if (depthTex > 0) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE1);
            GlStateManager.bindTexture(depthTex);
            compositeShader.setUniform1i("depthTex", 1);
            compositeShader.setUniform1i("hasDepth", 1);

            // Pass near/far planes for depth linearization
            compositeShader.setUniform1f("near", NEAR_PLANE);
            compositeShader.setUniform1f("far", farPlane);

            // Pass FOV for view-space reconstruction
            compositeShader.setUniform1f("fov", mc.gameSettings.fovSetting);
        } else {
            compositeShader.setUniform1i("hasDepth", 0);
        }

        // Set uniforms
        compositeShader.setUniform2f("resolution", target.framebufferWidth, target.framebufferHeight);
        compositeShader.setUniform2f("texelSize", 1.0f / target.framebufferWidth, 1.0f / target.framebufferHeight);

        // Bind bloom texture to texture unit 2
        if (enableBloom && bloomInitialized && bloomMipTextures[0] > 0) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE2);
            GlStateManager.bindTexture(bloomMipTextures[0]);
            compositeShader.setUniform1i("bloomTex", 2);
            compositeShader.setUniform1i("hasBloom", 1);
        } else {
            compositeShader.setUniform1i("hasBloom", 0);
        }

        // Bind sun shaft texture to texture unit 3
        if (hasSunShafts && sunShaftBuffer != null) {
            GlStateManager.setActiveTexture(GL13.GL_TEXTURE3);
            GlStateManager.bindTexture(sunShaftBuffer.framebufferTexture);
            compositeShader.setUniform1i("sunShaftTex", 3);
            compositeShader.setUniform1i("hasSunShafts", 1);
        } else {
            compositeShader.setUniform1i("hasSunShafts", 0);
        }

        // Feature toggles (intensities are now #defines in shader)
        compositeShader.setUniform1i("enableBloom", enableBloom ? 1 : 0);
        compositeShader.setUniform1i("enableTonemapping", enableTonemapping ? 1 : 0);
        compositeShader.setUniform1i("enableEdgeHighlight", enableEdgeHighlight ? 1 : 0);
        compositeShader.setUniform1i("enableSSAO", enableSSAO ? 1 : 0);
        compositeShader.setUniform1i("enableContactShadows", enableContactShadows ? 1 : 0);

        // Sun direction for contact shadows (normalize cached sun view position)
        if (sunPositionValid) {
            float x = cachedSunViewPosition[0];
            float y = cachedSunViewPosition[1];
            float z = cachedSunViewPosition[2];
            float len = (float) Math.sqrt(x*x + y*y + z*z);
            if (len > 0.0001f) {
                compositeShader.setUniform3f("sunDirection", x/len, y/len, z/len);
                compositeShader.setUniform1i("hasSunDirection", 1);
            } else {
                compositeShader.setUniform1i("hasSunDirection", 0);
            }
        } else {
            compositeShader.setUniform1i("hasSunDirection", 0);
        }

        // Sky light level (for disabling contact shadows underground)
        float skyLightLevel = 0.0f;
        if (mc.world != null && mc.player != null) {
            BlockPos playerPos = mc.player.getPosition();
            int skyLight = mc.world.getLightFor(EnumSkyBlock.SKY, playerPos);
            skyLightLevel = (float) skyLight / 15.0f;
        }
        compositeShader.setUniform1f("skyLightLevel", skyLightLevel);

        // Debug view mode (0=off, 1=depth, 2=normals, 3=SSAO)
        compositeShader.setUniform1i("debugView", debugView);

        // Exposure (from auto-exposure or default)
        compositeShader.setUniform1f("exposure", currentExposure);

        // Draw fullscreen quad
        drawFullscreenQuad();

        ShaderProgram.unbind();
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
    }

    private void copyFramebuffer(Framebuffer source, Framebuffer dest) {
        // Use framebuffer blit if available
        if (OpenGlHelper.isFramebufferEnabled()) {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.framebufferObject);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, dest.framebufferObject);
            GL30.glBlitFramebuffer(
                0, 0, source.framebufferWidth, source.framebufferHeight,
                0, 0, dest.framebufferWidth, dest.framebufferHeight,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST
            );
        }
    }

    private void drawFullscreenQuad() {
        GL11.glBegin(GL11.GL_QUADS);
        GL11.glTexCoord2f(0, 0);
        GL11.glVertex2f(0, 0);
        GL11.glTexCoord2f(1, 0);
        GL11.glVertex2f(1, 0);
        GL11.glTexCoord2f(1, 1);
        GL11.glVertex2f(1, 1);
        GL11.glTexCoord2f(0, 1);
        GL11.glVertex2f(0, 1);
        GL11.glEnd();
    }

    /**
     * Render sun shaft pass using occlusion + radial blur.
     * Based on GPU Gems 3 "Volumetric Light Scattering as a Post-Process".
     * Two passes: 1) Render occlusion mask, 2) Radial blur toward sun.
     * @return true if sun shafts were rendered (sun is visible)
     */
    private boolean renderSunShaftPass(float partialTicks) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) return false;

        // Calculate sun screen position
        float[] sunPos = getSunScreenPos(partialTicks);
        if (sunPos == null) {
            return false;
        }

        // ========================================
        // Pass 1: Render occlusion mask
        // Sky = white, geometry = black
        // ========================================
        sunShaftOcclusionBuffer.bindFramebuffer(false);
        GL11.glViewport(0, 0, sunShaftOcclusionBuffer.framebufferWidth, sunShaftOcclusionBuffer.framebufferHeight);

        GlStateManager.clearColor(0, 0, 0, 0);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);

        sunShaftOcclusionShader.bind();

        // Bind depth texture
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(depthTextureCopy);
        sunShaftOcclusionShader.setUniform1i("depthTex", 0);

        drawFullscreenQuad();
        ShaderProgram.unbind();

        // ========================================
        // Pass 2: Radial blur toward sun
        // ========================================
        sunShaftBuffer.bindFramebuffer(false);
        GL11.glViewport(0, 0, sunShaftBuffer.framebufferWidth, sunShaftBuffer.framebufferHeight);

        GlStateManager.clearColor(0, 0, 0, 0);
        GlStateManager.clear(GL11.GL_COLOR_BUFFER_BIT);

        sunShaftBlurShader.bind();

        // Bind occlusion texture
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);
        GlStateManager.bindTexture(sunShaftOcclusionBuffer.framebufferTexture);
        sunShaftBlurShader.setUniform1i("occlusionTex", 0);

        // Set sun position uniform
        sunShaftBlurShader.setUniform2f("sunScreenPos", sunPos[0], sunPos[1]);

        drawFullscreenQuad();

        ShaderProgram.unbind();
        GlStateManager.setActiveTexture(GL13.GL_TEXTURE0);

        return true;
    }

    // Buffer for reading GL projection matrix
    private FloatBuffer projectionBuffer = BufferUtils.createFloatBuffer(16);

    /**
     * Calculate sun position in screen space [0,1].
     *
     * Uses the cached sun view position (captured by MixinRenderGlobal during renderSky())
     * and projects it to screen space using the current projection matrix.
     *
     * This approach is how ShadersMod, OptiFine, and Iris calculate the sunPosition uniform.
     *
     * @return [x, y] screen position, or null if sun is not visible
     */
    private float[] getSunScreenPos(float partialTicks) {
        // Check if sun position was captured this frame
        if (!sunPositionValid) {
            return null;
        }

        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        if (world == null) return null;

        // Check if sun is up (visible in sky)
        float celestialAngle = world.getCelestialAngle(partialTicks);
        // Sun is visible when celestialAngle is in [0.73, 1.0] or [0.0, 0.27]
        boolean isSunUp = celestialAngle > 0.73f || celestialAngle < 0.27f;
        if (!isSunUp) return null;

        // Use cached sun position in view space
        float viewX = cachedSunViewPosition[0];
        float viewY = cachedSunViewPosition[1];
        float viewZ = cachedSunViewPosition[2];

        // Sun must be in front of camera (viewZ < 0 in OpenGL eye space)
        if (viewZ >= 0) return null;

        // Use cached projection matrix (captured during renderSky with perspective projection)
        // During post-processing, the current projection is orthographic, so we can't use it
        float[] proj = cachedProjectionMatrix;

        // Project to clip space
        float clipX = proj[0]*viewX + proj[4]*viewY + proj[8]*viewZ + proj[12];
        float clipY = proj[1]*viewX + proj[5]*viewY + proj[9]*viewZ + proj[13];
        float clipW = proj[3]*viewX + proj[7]*viewY + proj[11]*viewZ + proj[15];

        // Perspective divide to get NDC
        if (Math.abs(clipW) < 0.0001f) return null;
        float ndcX = clipX / clipW;
        float ndcY = clipY / clipW;

        // Map from NDC [-1,1] to screen [0,1]
        float screenX = ndcX * 0.5f + 0.5f;
        float screenY = ndcY * 0.5f + 0.5f;

        // Allow sun further off-screen for shafts that extend into view
        // Sun shafts can still be visible even when sun is quite far off-screen
        if (screenX < -1.0f || screenX > 2.0f || screenY < -1.0f || screenY > 2.0f) {
            return null;
        }

        return new float[] { screenX, screenY };
    }

    /**
     * Update auto-exposure based on scene luminance.
     * Samples from the lowest bloom mip level which provides a naturally averaged scene brightness.
     * This is much faster than multiple glReadPixels calls which stall the GPU pipeline.
     */
    private void updateAutoExposure(Framebuffer source) {
        // Calculate delta time
        long currentTime = System.nanoTime();
        float deltaTime;
        if (lastFrameTime == 0) {
            deltaTime = 1.0f / 60.0f;  // Assume 60fps on first frame
        } else {
            deltaTime = (currentTime - lastFrameTime) / 1_000_000_000.0f;
        }
        lastFrameTime = currentTime;

        // Clamp delta time to avoid huge jumps
        deltaTime = Math.min(deltaTime, 0.1f);

        // Sample from the lowest bloom mip level (already averaged, tiny resolution)
        // This avoids the GPU pipeline stalls from multiple glReadPixels calls
        if (!bloomInitialized || bloomMipFBOs[BLOOM_MIP_COUNT - 1] <= 0) {
            return;  // Bloom not ready yet
        }

        // Bind the lowest bloom mip FBO (typically ~30x17 pixels at 1080p)
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, bloomMipFBOs[BLOOM_MIP_COUNT - 1]);

        // Single pixel read from center of lowest mip - this tiny texture is already
        // a heavily averaged representation of the scene brightness
        int mipWidth = bloomMipWidths[BLOOM_MIP_COUNT - 1];
        int mipHeight = bloomMipHeights[BLOOM_MIP_COUNT - 1];

        // Use FloatBuffer for RGBA16F texture format
        FloatBuffer pixels = BufferUtils.createFloatBuffer(4);
        GL11.glReadPixels(mipWidth / 2, mipHeight / 2, 1, 1, GL11.GL_RGBA, GL11.GL_FLOAT, pixels);

        // Bloom mip is already in linear space (threshold-extracted bright areas)
        float r = Math.max(0.0f, pixels.get(0));
        float g = Math.max(0.0f, pixels.get(1));
        float b = Math.max(0.0f, pixels.get(2));

        // Calculate luminance (Rec. 709)
        float avgLuminance = 0.2126f * r + 0.7152f * g + 0.0722f * b;

        // Bloom mip only contains bright pixels above threshold, so we need to
        // account for this bias. Scale down and add base luminance estimate.
        // The bloom threshold is 0.85 in linear space, so most scene content is excluded.
        avgLuminance = avgLuminance * 0.5f + 0.15f;

        // Avoid division by zero and extreme values
        avgLuminance = Math.max(avgLuminance, 0.001f);

        // Calculate target exposure to bring average luminance to middle gray
        float targetExposure = targetMiddleGray / avgLuminance;

        // Clamp to reasonable range
        targetExposure = Math.max(minExposure, Math.min(maxExposure, targetExposure));

        // Smooth adaptation using exponential decay
        float adaptFactor = 1.0f - (float) Math.exp(-deltaTime * adaptationSpeed);
        currentExposure = currentExposure + (targetExposure - currentExposure) * adaptFactor;

        // Unbind FBO
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
    }

    /**
     * Get the depth texture from a framebuffer using reflection.
     * The MixinFramebuffer adds a 'michaelcraft$depthTexture' field to Framebuffer.
     */
    private int getDepthTexture(Framebuffer framebuffer) {
        if (!depthFieldInitialized) {
            depthFieldInitialized = true;
            try {
                // MixinFramebuffer adds this field with @Unique annotation
                depthTextureField = Framebuffer.class.getField("michaelcraft$depthTexture");
                Michaelcraft.LOGGER.info("Successfully found depth texture field in Framebuffer (via MixinFramebuffer)");
            } catch (NoSuchFieldException e) {
                Michaelcraft.LOGGER.warn("Depth texture field not found - MixinFramebuffer may not be loaded");
                depthTextureField = null;
            }
        }

        if (depthTextureField != null) {
            try {
                return depthTextureField.getInt(framebuffer);
            } catch (IllegalAccessException e) {
                Michaelcraft.LOGGER.error("Failed to access depth texture field", e);
            }
        }
        return -1;
    }

    // Feature toggle setters and getters (intensities/thresholds are now in shaders)
    public void setEnableBloom(boolean enable) { this.enableBloom = enable; }
    public boolean isBloomEnabled() { return enableBloom; }

    public void setEnableTonemapping(boolean enable) { this.enableTonemapping = enable; }
    public boolean isTonemappingEnabled() { return enableTonemapping; }

    public void setEnableEdgeHighlight(boolean enable) { this.enableEdgeHighlight = enable; }
    public boolean isEdgeHighlightEnabled() { return enableEdgeHighlight; }

    public void setEnableSSAO(boolean enable) { this.enableSSAO = enable; }
    public boolean isSSAOEnabled() { return enableSSAO; }

    public void setEnableCMAA(boolean enable) { this.enableCMAA = enable; }
    public boolean isCMAAEnabled() { return enableCMAA; }

    public void setEnableSunShafts(boolean enable) { this.enableSunShafts = enable; }
    public boolean isSunShaftsEnabled() { return enableSunShafts; }

    public void setEnableContactShadows(boolean enable) { this.enableContactShadows = enable; }
    public boolean isContactShadowsEnabled() { return enableContactShadows; }

    // Debug view mode: 0=off, 1=depth, 2=normals, 3=SSAO
    public void setDebugView(int mode) { this.debugView = mode; }
    public int getDebugView() { return debugView; }
    public void cycleDebugView() {
        debugView = (debugView + 1) % 4;
        String[] names = {"Off", "Depth", "Normals", "SSAO"};
        Michaelcraft.LOGGER.info("Debug view: {}", names[debugView]);
    }

    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isEnabled() { return enabled && initialized; }
    public boolean hasDepthAccess() { return depthTextureField != null; }

    // Auto-exposure
    public void setEnableAutoExposure(boolean enable) { this.enableAutoExposure = enable; }
    public boolean isAutoExposureEnabled() { return enableAutoExposure; }

    // Dev shader path methods
    public void setDevShaderPath(String path) {
        this.devShaderPath = (path != null && !path.trim().isEmpty()) ? path.trim() : null;
    }

    public String getDevShaderPath() {
        return devShaderPath;
    }

    public boolean isDevMode() {
        return devShaderPath != null;
    }

    /**
     * Reload all shaders from disk.
     * Only works when devShaderPath is set.
     * @return true if all shaders recompiled successfully
     */
    public boolean reloadShaders() {
        if (devShaderPath == null) {
            Michaelcraft.LOGGER.warn("Cannot reload shaders: no dev shader path set");
            return false;
        }

        Michaelcraft.LOGGER.info("Reloading shaders from: {}", devShaderPath);
        boolean success = true;

        if (!compositeShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload composite shader");
            success = false;
        }
        if (!bloomDownsampleShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload bloom downsample shader");
            success = false;
        }
        if (!bloomUpsampleShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload bloom upsample shader");
            success = false;
        }
        if (!cmaaEdgeShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload CMAA edge shader");
            success = false;
        }
        if (!cmaaBlendShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload CMAA blend shader");
            success = false;
        }
        if (!sunShaftOcclusionShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload sun shaft occlusion shader");
            success = false;
        }
        if (!sunShaftBlurShader.compile()) {
            Michaelcraft.LOGGER.error("Failed to reload sun shaft blur shader");
            success = false;
        }

        if (success) {
            Michaelcraft.LOGGER.info("All shaders reloaded successfully");
        } else {
            Michaelcraft.LOGGER.error("Some shaders failed to reload");
        }

        return success;
    }

    /**
     * Clean up resources.
     */
    public void cleanup() {
        if (compositeShader != null) {
            compositeShader.cleanup();
        }
        if (bloomDownsampleShader != null) {
            bloomDownsampleShader.cleanup();
        }
        if (bloomUpsampleShader != null) {
            bloomUpsampleShader.cleanup();
        }
        if (cmaaEdgeShader != null) {
            cmaaEdgeShader.cleanup();
        }
        if (cmaaBlendShader != null) {
            cmaaBlendShader.cleanup();
        }
        if (sunShaftOcclusionShader != null) {
            sunShaftOcclusionShader.cleanup();
        }
        if (sunShaftBlurShader != null) {
            sunShaftBlurShader.cleanup();
        }
        if (workBuffer != null) {
            workBuffer.deleteFramebuffer();
        }
        if (workBuffer2 != null) {
            workBuffer2.deleteFramebuffer();
        }
        if (sunShaftOcclusionBuffer != null) {
            sunShaftOcclusionBuffer.deleteFramebuffer();
        }
        if (sunShaftBuffer != null) {
            sunShaftBuffer.deleteFramebuffer();
        }
        // Clean up bloom mip chain
        cleanupBloomMipChain();
        // Clean up CMAA edge texture
        cleanupCMAAEdgeTexture();
        // Clean up our depth copy resources
        if (depthTextureCopy > 0) {
            GL11.glDeleteTextures(depthTextureCopy);
            depthTextureCopy = -1;
        }
        if (depthCopyFBO > 0) {
            GL30.glDeleteFramebuffers(depthCopyFBO);
            depthCopyFBO = -1;
        }
        depthCopyWidth = -1;
        depthCopyHeight = -1;
        // Note: The source depth texture is owned by the coremod and cleaned up there
        cachedDepthTexture = -1;
        initialized = false;
        Michaelcraft.LOGGER.info("Post-processing pipeline cleaned up.");
    }
}
