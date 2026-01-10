package net.mbullington.michaelcraft.mixin.client;

import net.mbullington.michaelcraft.client.postprocess.PostProcessPipeline;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin to inject post-processing after world rendering but BEFORE hand rendering.
 *
 * CRITICAL: In renderWorldPass, the depth buffer is cleared BEFORE renderHand:
 *   if (this.field_175074_C) {
 *       GlStateManager.clear(256);  // <- clears depth to 1.0
 *       this.renderHand(...);
 *   }
 *
 * We apply post-processing BEFORE the depth clear so:
 * 1. Post-processing sees the world depth (for SSAO, etc.)
 * 2. Hand renders AFTER post-processing, on top of the processed result
 * 3. Hand is not affected by bloom, SSAO, tonemapping, etc.
 *
 * In the deobfuscated code, this is GlStateManager.clear(I)V with ordinal 1
 * (the second clear call in renderWorldPass - first one clears color+depth at start).
 */
@Mixin(EntityRenderer.class)
public class MixinEntityRenderer {

    /**
     * Capture depth AND apply post-processing BEFORE the depth-only clear.
     *
     * This ensures:
     * 1. We capture world depth before it's cleared
     * 2. Post-processing is applied to the world (not the hand)
     * 3. The hand renders AFTER post-processing, on top of the result
     *
     * The target is the second clear() call in renderWorldPass which clears ONLY depth (256).
     * The first clear() at the start of the method clears both color and depth (16640).
     */
    @Inject(method = "renderWorldPass",
            at = @At(value = "INVOKE",
                     target = "Lnet/minecraft/client/renderer/GlStateManager;clear(I)V",
                     ordinal = 1,
                     shift = At.Shift.BEFORE))
    private void michaelcraft$captureDepthAndApplyPostProcess(int pass, float partialTicks, long finishTimeNano, CallbackInfo ci) {
        if (pass == 2) {
            // First capture the world depth (before MC clears it)
            PostProcessPipeline.getInstance().captureWorldDepth();
            // Then apply post-processing to the world (before hand is rendered)
            PostProcessPipeline.getInstance().render(partialTicks);
        }
    }
}
